package com.ninemoonsmusic.dbmeter.domain.map

import kotlin.math.floor

object CoarseLocationGrid {
    const val CELL_STEP_DEG = 0.05
    const val MIN_LAT = -85.0
    const val MAX_LAT = 85.0
    const val MIN_LON = -180.0
    const val MAX_LON = 180.0
    private const val ANTIMERIDIAN_LON_INDEX = 3600

    /**
     * Quantizes raw WGS-84 coordinates into a ~5.5 km x 5.5 km coarse grid cell.
     * Mirrors the PostgreSQL `submit_noise_report` formula:
     * 1) Reject non-finite values
     * 2) Clamp lat to [-85, 85] and lon to [-180, 180] BEFORE indexing
     * 3) Index via floor(val / 0.05 + 0.5)
     * 4) Normalize antimeridian index 3600 -> -3600 so +180.0 and -180.0 share one cell
     */
    fun snapToCell(lat: Double, lon: Double): CoarseCell? {
        if (!lat.isFinite() || !lon.isFinite()) return null

        val clampedLat = lat.coerceIn(MIN_LAT, MAX_LAT)
        val clampedLon = lon.coerceIn(MIN_LON, MAX_LON)

        val latIndex = floor(clampedLat * 20.0 + 0.5).toInt()
        val rawLonIndex = floor(clampedLon * 20.0 + 0.5).toInt()
        val lonIndex = if (rawLonIndex == ANTIMERIDIAN_LON_INDEX) {
            -ANTIMERIDIAN_LON_INDEX
        } else {
            rawLonIndex
        }

        val cellLat = (latIndex * 5L) / 100.0
        val cellLon = (lonIndex * 5L) / 100.0

        return CoarseCell(
            cellId = "g_${latIndex}_${lonIndex}",
            cellLat = cellLat,
            cellLon = cellLon
        )
    }
}
