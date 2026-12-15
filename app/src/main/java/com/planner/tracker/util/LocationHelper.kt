package com.planner.tracker.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class LocationResult(
    val latitude: Double,
    val longitude: Double,
    val locationName: String?
)

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    /**
     * 현재 위치를 가져옵니다. 위치 권한이 없거나 실패 시 null 반환.
     * 현재 GPS 위치 조회 후 실패 시 최근 위치(lastLocation)를 fallback으로 사용합니다.
     */
    suspend fun getCurrentLocation(context: Context): LocationResult? {
        if (!hasLocationPermission(context)) return null

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val freshLocation = withTimeoutOrNull(8_000L) {
            try {
                val cancellationSource = CancellationTokenSource()
                suspendCancellableCoroutine<Location?> { cont ->
                    cont.invokeOnCancellation { cancellationSource.cancel() }
                    try {
                        @Suppress("MissingPermission")
                        fusedClient.getCurrentLocation(
                            Priority.PRIORITY_HIGH_ACCURACY,
                            cancellationSource.token
                        ).addOnSuccessListener { loc: Location? ->
                            cont.resume(loc)
                        }.addOnFailureListener {
                            cont.resume(null)
                        }
                    } catch (e: SecurityException) {
                        cont.resume(null)
                    }
                }
            } catch (e: Exception) {
                null
            }
        }

        val location = freshLocation ?: withTimeoutOrNull(3_000L) {
            try {
                suspendCancellableCoroutine<Location?> { cont ->
                    try {
                        @Suppress("MissingPermission")
                        fusedClient.lastLocation
                            .addOnSuccessListener { loc: Location? -> cont.resume(loc) }
                            .addOnFailureListener { cont.resume(null) }
                    } catch (e: SecurityException) {
                        cont.resume(null)
                    }
                }
            } catch (e: Exception) {
                null
            }
        } ?: return null

        val lat = location.latitude
        val lng = location.longitude
        val name = reverseGeocode(context, lat, lng)
        return LocationResult(lat, lng, name)
    }

    /**
     * 위도/경도를 주소(동/구 단위)로 변환합니다.
     */
    private suspend fun reverseGeocode(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        try {
            val geocoder = Geocoder(context, Locale.KOREA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(3_000L) {
                    suspendCancellableCoroutine<String?> { cont ->
                        geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                            val addr = addresses.firstOrNull()
                            val name = formatAddress(addr?.thoroughfare, addr?.subLocality, addr?.locality, addr?.adminArea)
                            if (cont.isActive) cont.resume(name)
                        }
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                val addr = addresses?.firstOrNull()
                formatAddress(addr?.thoroughfare, addr?.subLocality, addr?.locality, addr?.adminArea)
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 주소 구성요소를 "구 동" 형식으로 조합합니다.
     */
    private fun formatAddress(
        thoroughfare: String?,   // 도로명/동
        subLocality: String?,    // 동/읍
        locality: String?,       // 시/군/구
        adminArea: String?       // 도/특별시
    ): String? {
        val parts = listOfNotNull(locality, subLocality ?: thoroughfare)
        return if (parts.isNotEmpty()) parts.joinToString(" ") else adminArea
    }
}
