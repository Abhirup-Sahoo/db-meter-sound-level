package com.ninemoonsmusic.dbmeter.data.map

import com.ninemoonsmusic.dbmeter.domain.map.GeoBounds
import com.ninemoonsmusic.dbmeter.domain.map.NoiseDataOrigin
import com.ninemoonsmusic.dbmeter.domain.map.NoiseDatasetKind
import com.ninemoonsmusic.dbmeter.domain.map.NoisePlanetFeature
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure JVM parser for Noise-Planet / NoiseCapture GeoJSON exports:
 * - `*.areas.geojson` (15 m hexagon polygons with `laeq`, `la50`, `measure_count`, first/last timestamps)
 * - `*.tracks.geojson` (session points/bboxes with `noise_level`, `time_length`, `time_epoch`, `time_ISO8601`)
 * - `*.points.geojson` (1 s points with `noise_level`, `time_epoch`, `time_ISO8601`, `accuracy`)
 */
object NoisePlanetGeoJsonParser {

    const val DEFAULT_MAX_FEATURES = 1_500

    fun parse(
        jsonText: String,
        kind: NoiseDatasetKind,
        country: String,
        regionName: String,
        bounds: GeoBounds? = null,
        maxFeatures: Int = DEFAULT_MAX_FEATURES
    ): Result<List<NoisePlanetFeature>> = runCatching {
        if (jsonText.isBlank()) return@runCatching emptyList()
        val root = JSONObject(jsonText)
        val features = root.optJSONArray("features") ?: return@runCatching emptyList()
        val result = ArrayList<NoisePlanetFeature>(minOf(features.length(), maxFeatures))

        for (i in 0 until features.length()) {
            if (result.size >= maxFeatures) break
            val feat = features.optJSONObject(i) ?: continue
            val props = feat.optJSONObject("properties") ?: continue
            val geom = feat.optJSONObject("geometry") ?: continue
            val parsed = parseFeature(
                index = i,
                kind = kind,
                country = country,
                regionName = regionName,
                props = props,
                geom = geom
            ) ?: continue
            if (bounds != null && !bounds.contains(parsed.centerLat, parsed.centerLon)) continue
            result.add(parsed)
        }
        result
    }

    private fun parseFeature(
        index: Int,
        kind: NoiseDatasetKind,
        country: String,
        regionName: String,
        props: JSONObject,
        geom: JSONObject
    ): NoisePlanetFeature? {
        val geomType = geom.optString("type", "")
        val coords = geom.optJSONArray("coordinates") ?: return null

        val (centerLat, centerLon, ring) = when (geomType) {
            "Polygon" -> extractPolygonCentroidAndRing(coords) ?: return null
            "MultiPolygon" -> {
                val firstPoly = coords.optJSONArray(0) ?: return null
                extractPolygonCentroidAndRing(firstPoly) ?: return null
            }
            "Point" -> {
                val lon = coords.optDouble(0, Double.NaN)
                val lat = coords.optDouble(1, Double.NaN)
                if (!isValidCoord(lat, lon)) return null
                Triple(lat, lon, emptyList())
            }
            else -> return null
        }

        val laeq = when (kind) {
            NoiseDatasetKind.AREA_HEXAGON -> props.optFiniteDouble("laeq") ?: props.optFiniteDouble("noise_level")
            NoiseDatasetKind.TRACK_SESSION, NoiseDatasetKind.POINT_SAMPLE ->
                props.optFiniteDouble("noise_level") ?: props.optFiniteDouble("laeq")
        } ?: return null

        if (laeq !in 0.0..130.0) return null

        val la50 = props.optFiniteDouble("la50")?.takeIf { it in 0.0..130.0 }
        val measureCount = when (kind) {
            NoiseDatasetKind.AREA_HEXAGON -> props.optInt("measure_count", 1).coerceAtLeast(1)
            NoiseDatasetKind.TRACK_SESSION -> props.optFiniteDouble("time_length")?.toInt()?.coerceAtLeast(1) ?: 1
            NoiseDatasetKind.POINT_SAMPLE -> 1
        }

        val firstEpoch = when (kind) {
            NoiseDatasetKind.AREA_HEXAGON -> props.optPositiveLong("first_measure_epoch")
                ?: props.optPositiveLong("last_measure_epoch")
            NoiseDatasetKind.TRACK_SESSION, NoiseDatasetKind.POINT_SAMPLE ->
                props.optPositiveLong("time_epoch") ?: props.optPositiveLong("time_gps_epoch")
        }
        val lastEpoch = when (kind) {
            NoiseDatasetKind.AREA_HEXAGON -> props.optPositiveLong("last_measure_epoch") ?: firstEpoch
            NoiseDatasetKind.TRACK_SESSION, NoiseDatasetKind.POINT_SAMPLE -> firstEpoch
        }

        val firstIso = when (kind) {
            NoiseDatasetKind.AREA_HEXAGON -> props.optNonBlankString("first_measure_ISO_8601")
                ?: props.optNonBlankString("last_measure_ISO_8601")
            NoiseDatasetKind.TRACK_SESSION, NoiseDatasetKind.POINT_SAMPLE ->
                props.optNonBlankString("time_ISO8601") ?: props.optNonBlankString("time_gps_ISO8601")
        }
        val lastIso = when (kind) {
            NoiseDatasetKind.AREA_HEXAGON -> props.optNonBlankString("last_measure_ISO_8601") ?: firstIso
            NoiseDatasetKind.TRACK_SESSION, NoiseDatasetKind.POINT_SAMPLE -> firstIso
        }

        val stableId = when (kind) {
            NoiseDatasetKind.AREA_HEXAGON -> {
                val q = props.optString("cell_q", "")
                val r = props.optString("cell_r", "")
                if (q.isNotBlank() && r.isNotBlank()) "area_${q}_${r}" else "area_${regionName}_$index"
            }
            NoiseDatasetKind.TRACK_SESSION -> {
                props.optNonBlankString("track_uuid")
                    ?: props.optNonBlankString("pk_track")?.let { "track_$it" }
                    ?: "track_${regionName}_$index"
            }
            NoiseDatasetKind.POINT_SAMPLE -> {
                val pk = props.optNonBlankString("pk_track") ?: "$index"
                "pt_${pk}_${firstEpoch ?: index}"
            }
        }

        return NoisePlanetFeature(
            id = stableId,
            kind = kind,
            country = country,
            regionName = regionName,
            centerLat = centerLat,
            centerLon = centerLon,
            polygonRing = ring,
            laeqDb = laeq,
            la50Db = la50,
            measureCount = measureCount,
            firstMeasureEpochMs = firstEpoch,
            lastMeasureEpochMs = lastEpoch,
            firstMeasureIso = firstIso,
            lastMeasureIso = lastIso,
            origin = NoiseDataOrigin.MEASURED_COMMUNITY
        )
    }

    private fun extractPolygonCentroidAndRing(
        polygonCoords: JSONArray
    ): Triple<Double, Double, List<Pair<Double, Double>>>? {
        val outerRing = polygonCoords.optJSONArray(0) ?: return null
        if (outerRing.length() < 3) return null
        val ring = ArrayList<Pair<Double, Double>>(outerRing.length())
        var sumLat = 0.0
        var sumLon = 0.0
        var count = 0
        for (i in 0 until outerRing.length()) {
            val pt = outerRing.optJSONArray(i) ?: continue
            val lon = pt.optDouble(0, Double.NaN)
            val lat = pt.optDouble(1, Double.NaN)
            if (!isValidCoord(lat, lon)) continue
            ring.add(lon to lat)
            // Exclude closing duplicate vertex from centroid average
            val isClosingDuplicate = i == outerRing.length() - 1 &&
                ring.size >= 2 &&
                lon == ring.first().first &&
                lat == ring.first().second
            if (!isClosingDuplicate) {
                sumLat += lat
                sumLon += lon
                count++
            }
        }
        if (count == 0 || ring.size < 3) return null
        return Triple(sumLat / count, sumLon / count, ring)
    }

    private fun isValidCoord(lat: Double, lon: Double): Boolean =
        lat.isFinite() && lon.isFinite() && lat in -85.0..85.0 && lon in -180.0..180.0

    private fun JSONObject.optFiniteDouble(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val v = optDouble(key, Double.NaN)
        return if (v.isFinite()) v else null
    }

    private fun JSONObject.optPositiveLong(key: String): Long? {
        if (!has(key) || isNull(key)) return null
        val v = optLong(key, 0L)
        return if (v > 0L) v else null
    }

    private fun JSONObject.optNonBlankString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        val s = optString(key, "").trim()
        return if (s.isNotEmpty() && !s.equals("null", ignoreCase = true)) s else null
    }
}
