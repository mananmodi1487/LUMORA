package io.github.mananmodi1487.lumora.data

import io.github.mananmodi1487.lumora.domain.model.ColorGradeParams
import io.github.mananmodi1487.lumora.domain.model.ColorProfileType
import io.github.mananmodi1487.lumora.domain.model.CurvePoint
import io.github.mananmodi1487.lumora.domain.model.HslAdjustment
import io.github.mananmodi1487.lumora.domain.model.HslChannel
import io.github.mananmodi1487.lumora.domain.model.RgbCurves
import org.json.JSONArray
import org.json.JSONObject

object ProfileSerialization {

    fun toJson(params: ColorGradeParams): String {
        val root = JSONObject().apply {
            put("profileId", params.profileId)
            put("name", params.name)
            put("profileType", params.profileType.name)
            put("intensity", params.intensity.toDouble())
            put("exposureEv", params.exposureEv.toDouble())
            put("contrast", params.contrast.toDouble())
            put("highlights", params.highlights.toDouble())
            put("shadows", params.shadows.toDouble())
            put("whites", params.whites.toDouble())
            put("blacks", params.blacks.toDouble())
            put("temperature", params.temperature.toDouble())
            put("tint", params.tint.toDouble())
            put("vibrance", params.vibrance.toDouble())
            put("saturation", params.saturation.toDouble())
            put("sharpness", params.sharpness.toDouble())
            put("grain", params.grain.toDouble())
            put("vignette", params.vignette.toDouble())
            put("noiseReduction", params.noiseReduction.toDouble())
            put("shadowTintCool", params.shadowTintCool.toDouble())
            put("highlightTintWarm", params.highlightTintWarm.toDouble())
            put("isBuiltIn", params.isBuiltIn)
            put("updatedAtMs", params.updatedAtMs)

            val hslObj = JSONObject()
            for ((channel, adj) in params.hsl) {
                hslObj.put(
                    channel.name,
                    JSONObject().apply {
                        put("h", adj.hueShift.toDouble())
                        put("s", adj.saturation.toDouble())
                        put("l", adj.luminance.toDouble())
                    }
                )
            }
            put("hsl", hslObj)

            put(
                "curves",
                JSONObject().apply {
                    put("master", encodeCurve(params.curves.master))
                    put("red", encodeCurve(params.curves.red))
                    put("green", encodeCurve(params.curves.green))
                    put("blue", encodeCurve(params.curves.blue))
                }
            )
        }
        return root.toString()
    }

    fun fromJson(json: String): ColorGradeParams? {
        return runCatching {
            val obj = JSONObject(json)
            val typeName = obj.optString("profileType", ColorProfileType.CUSTOM.name)
            val profileType = runCatching { ColorProfileType.valueOf(typeName) }
                .getOrDefault(ColorProfileType.CUSTOM)

            val hslMap = mutableMapOf<HslChannel, HslAdjustment>()
            val hslObj = obj.optJSONObject("hsl")
            if (hslObj != null) {
                for (channel in HslChannel.entries) {
                    val chObj = hslObj.optJSONObject(channel.name) ?: continue
                    hslMap[channel] = HslAdjustment(
                        hueShift = chObj.optDouble("h", 0.0).toFloat(),
                        saturation = chObj.optDouble("s", 0.0).toFloat(),
                        luminance = chObj.optDouble("l", 0.0).toFloat()
                    )
                }
            }

            val curvesObj = obj.optJSONObject("curves")
            val curves = if (curvesObj != null) {
                RgbCurves(
                    master = decodeCurve(curvesObj.optJSONArray("master")),
                    red = decodeCurve(curvesObj.optJSONArray("red")),
                    green = decodeCurve(curvesObj.optJSONArray("green")),
                    blue = decodeCurve(curvesObj.optJSONArray("blue"))
                )
            } else {
                RgbCurves()
            }

            ColorGradeParams(
                profileId = obj.optString("profileId", "custom_restored"),
                name = obj.optString("name", "Custom Look"),
                profileType = profileType,
                intensity = obj.optDouble("intensity", 1.0).toFloat(),
                exposureEv = obj.optDouble("exposureEv", 0.0).toFloat(),
                contrast = obj.optDouble("contrast", 0.0).toFloat(),
                highlights = obj.optDouble("highlights", 0.0).toFloat(),
                shadows = obj.optDouble("shadows", 0.0).toFloat(),
                whites = obj.optDouble("whites", 0.0).toFloat(),
                blacks = obj.optDouble("blacks", 0.0).toFloat(),
                temperature = obj.optDouble("temperature", 0.0).toFloat(),
                tint = obj.optDouble("tint", 0.0).toFloat(),
                vibrance = obj.optDouble("vibrance", 0.0).toFloat(),
                saturation = obj.optDouble("saturation", 0.0).toFloat(),
                sharpness = obj.optDouble("sharpness", 0.15).toFloat(),
                grain = obj.optDouble("grain", 0.0).toFloat(),
                vignette = obj.optDouble("vignette", 0.0).toFloat(),
                noiseReduction = obj.optDouble("noiseReduction", 0.0).toFloat(),
                shadowTintCool = obj.optDouble("shadowTintCool", 0.0).toFloat(),
                highlightTintWarm = obj.optDouble("highlightTintWarm", 0.0).toFloat(),
                hsl = hslMap,
                curves = curves,
                isBuiltIn = obj.optBoolean("isBuiltIn", false),
                updatedAtMs = obj.optLong("updatedAtMs", 0L)
            )
        }.getOrNull()
    }

    private fun encodeCurve(points: List<CurvePoint>): JSONArray {
        val arr = JSONArray()
        for (p in points) {
            arr.put(JSONObject().apply {
                put("x", p.x.toDouble())
                put("y", p.y.toDouble())
            })
        }
        return arr
    }

    private fun decodeCurve(arr: JSONArray?): List<CurvePoint> {
        if (arr == null || arr.length() < 2) return RgbCurves.defaultCurve()
        val list = mutableListOf<CurvePoint>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            list.add(
                CurvePoint(
                    x = item.optDouble("x", 0.0).toFloat().coerceIn(0f, 1f),
                    y = item.optDouble("y", 0.0).toFloat().coerceIn(0f, 1f)
                )
            )
        }
        return if (list.size >= 2) list.sortedBy { it.x } else RgbCurves.defaultCurve()
    }
}
