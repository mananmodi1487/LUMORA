use jni::objects::{JClass, JFloatArray, JIntArray};
use jni::sys::{jboolean, jfloat, jint, jstring, JNI_TRUE};
use jni::JNIEnv;

use crate::color::{
    compute_adaptive_natural_params, compute_preview_color_matrix, process_argb_buffer,
    ColorGradeConfig, CurvePoint, HslAdjustment, ProfileKind, RgbCurves,
};
use crate::image::{analyze_image_stats, ImageStatsResult};

#[no_mangle]
pub extern "system" fn Java_io_github_mananmodi1487_lumora_processing_LumoraJniBridge_nativeGetVersion(
    env: JNIEnv,
    _class: JClass,
) -> jstring {
    env.new_string("lumora_engine Rust JNI v0.2.0")
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[no_mangle]
pub extern "system" fn Java_io_github_mananmodi1487_lumora_processing_LumoraJniBridge_nativeAnalyzeImageStats<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    argb_pixels: JIntArray<'local>,
    width: jint,
    height: jint,
) -> JFloatArray<'local> {
    let len = env.get_array_length(&argb_pixels).unwrap_or(0) as usize;
    let mut buf = vec![0_i32; len];
    if len > 0 {
        let _ = env.get_int_array_region(&argb_pixels, 0, &mut buf);
    }

    let stats = analyze_image_stats(&buf, width.max(0) as usize, height.max(0) as usize);
    let packed = pack_stats(&stats);

    let out = env
        .new_float_array(packed.len() as i32)
        .expect("Failed to allocate float stats array");
    let _ = env.set_float_array_region(&out, 0, &packed);
    out
}

#[no_mangle]
pub extern "system" fn Java_io_github_mananmodi1487_lumora_processing_LumoraJniBridge_nativeComputeAdaptiveParams<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    stats_scalars: JFloatArray<'local>,
    intensity: jfloat,
    is_night: jboolean,
    is_portrait: jboolean,
    is_hdr: jboolean,
) -> JFloatArray<'local> {
    let mut s_buf = [0_f32; 9];
    let len = (env.get_array_length(&stats_scalars).unwrap_or(0) as usize).min(9);
    if len > 0 {
        let _ = env.get_float_array_region(&stats_scalars, 0, &mut s_buf[..len]);
    }
    let stats = unpack_stats_scalars(&s_buf);
    let cfg = compute_adaptive_natural_params(
        &stats,
        intensity,
        is_night == JNI_TRUE,
        is_portrait == JNI_TRUE,
        is_hdr == JNI_TRUE,
    );
    let packed = pack_grade_scalars(&cfg);
    let out = env
        .new_float_array(packed.len() as i32)
        .expect("Failed to allocate adaptive params float array");
    let _ = env.set_float_array_region(&out, 0, &packed);
    out
}

#[no_mangle]
pub extern "system" fn Java_io_github_mananmodi1487_lumora_processing_LumoraJniBridge_nativeProcessArgbBuffer<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    src_pixels: JIntArray<'local>,
    width: jint,
    height: jint,
    params_array: JFloatArray<'local>,
    hsl_array: JFloatArray<'local>,
    curves_array: JFloatArray<'local>,
    optional_stats: JFloatArray<'local>,
) -> JIntArray<'local> {
    let px_len = env.get_array_length(&src_pixels).unwrap_or(0) as usize;
    let mut src = vec![0_i32; px_len];
    if px_len > 0 {
        let _ = env.get_int_array_region(&src_pixels, 0, &mut src);
    }

    let cfg = decode_config(&mut env, &params_array, &hsl_array, &curves_array);
    let stats_opt = decode_optional_stats(&mut env, &optional_stats);

    let processed = process_argb_buffer(
        &src,
        width.max(0) as usize,
        height.max(0) as usize,
        &cfg,
        stats_opt.as_ref(),
    );

    let out = env
        .new_int_array(processed.len() as i32)
        .expect("Failed to allocate ARGB output array");
    let _ = env.set_int_array_region(&out, 0, &processed);
    out
}

#[no_mangle]
pub extern "system" fn Java_io_github_mananmodi1487_lumora_processing_LumoraJniBridge_nativeComputePreviewColorMatrix<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    params_array: JFloatArray<'local>,
    optional_stats: JFloatArray<'local>,
) -> JFloatArray<'local> {
    let mut p_buf = [0_f32; 18];
    let p_len = (env.get_array_length(&params_array).unwrap_or(0) as usize).min(18);
    if p_len > 0 {
        let _ = env.get_float_array_region(&params_array, 0, &mut p_buf[..p_len]);
    }
    let cfg = unpack_grade_scalars(&p_buf);
    let stats_opt = decode_optional_stats(&mut env, &optional_stats);
    let matrix = compute_preview_color_matrix(&cfg, stats_opt.as_ref());

    let out = env
        .new_float_array(20)
        .expect("Failed to allocate color matrix array");
    let _ = env.set_float_array_region(&out, 0, &matrix);
    out
}

fn pack_stats(stats: &ImageStatsResult) -> Vec<f32> {
    let mut out = Vec::with_capacity(9 + 256);
    out.extend_from_slice(&[
        stats.mean_luma,
        stats.shadow_ratio,
        stats.highlight_ratio,
        stats.dynamic_range_estimate,
        stats.color_cast_r,
        stats.color_cast_g,
        stats.color_cast_b,
        stats.saturation_mean,
        stats.skin_tone_ratio,
    ]);
    for &b in &stats.histogram_luma {
        out.push(b as f32);
    }
    for &b in &stats.histogram_r {
        out.push(b as f32);
    }
    for &b in &stats.histogram_g {
        out.push(b as f32);
    }
    for &b in &stats.histogram_b {
        out.push(b as f32);
    }
    out
}

fn unpack_stats_scalars(s: &[f32; 9]) -> ImageStatsResult {
    ImageStatsResult {
        mean_luma: s[0],
        shadow_ratio: s[1],
        highlight_ratio: s[2],
        dynamic_range_estimate: s[3],
        color_cast_r: s[4],
        color_cast_g: s[5],
        color_cast_b: s[6],
        saturation_mean: s[7],
        skin_tone_ratio: s[8],
        ..ImageStatsResult::default()
    }
}

fn pack_grade_scalars(cfg: &ColorGradeConfig) -> [f32; 18] {
    [
        cfg.profile_kind as i32 as f32,
        cfg.intensity,
        cfg.exposure_ev,
        cfg.contrast,
        cfg.highlights,
        cfg.shadows,
        cfg.whites,
        cfg.blacks,
        cfg.temperature,
        cfg.tint,
        cfg.vibrance,
        cfg.saturation,
        cfg.sharpness,
        cfg.noise_reduction,
        cfg.grain,
        cfg.vignette,
        cfg.shadow_tint_cool,
        cfg.highlight_tint_warm,
    ]
}

fn unpack_grade_scalars(p: &[f32; 18]) -> ColorGradeConfig {
    let kind = ProfileKind::from_code(p[0].round() as i32);
    ColorGradeConfig {
        profile_kind: kind,
        intensity: p[1],
        exposure_ev: p[2],
        contrast: p[3],
        highlights: p[4],
        shadows: p[5],
        whites: p[6],
        blacks: p[7],
        temperature: p[8],
        tint: p[9],
        vibrance: p[10],
        saturation: p[11],
        sharpness: p[12],
        noise_reduction: p[13],
        grain: p[14],
        vignette: p[15],
        shadow_tint_cool: p[16],
        highlight_tint_warm: p[17],
        hsl: [HslAdjustment::default(); 8],
        curves: RgbCurves::identity(),
    }
}

fn decode_optional_stats(env: &mut JNIEnv, optional_stats: &JFloatArray) -> Option<ImageStatsResult> {
    let len = env.get_array_length(optional_stats).unwrap_or(0) as usize;
    if len < 9 {
        return None;
    }
    let mut buf = [0_f32; 9];
    let _ = env.get_float_array_region(optional_stats, 0, &mut buf);
    Some(unpack_stats_scalars(&buf))
}

fn decode_config(
    env: &mut JNIEnv,
    params_array: &JFloatArray,
    hsl_array: &JFloatArray,
    curves_array: &JFloatArray,
) -> ColorGradeConfig {
    let mut p_buf = [0_f32; 18];
    let p_len = (env.get_array_length(params_array).unwrap_or(0) as usize).min(18);
    if p_len > 0 {
        let _ = env.get_float_array_region(params_array, 0, &mut p_buf[..p_len]);
    }
    let mut cfg = unpack_grade_scalars(&p_buf);

    let h_len = env.get_array_length(hsl_array).unwrap_or(0) as usize;
    if h_len >= 24 {
        let mut h_buf = [0_f32; 24];
        let _ = env.get_float_array_region(hsl_array, 0, &mut h_buf);
        for i in 0..8 {
            cfg.hsl[i] = HslAdjustment {
                hue_shift: h_buf[i * 3],
                saturation: h_buf[i * 3 + 1],
                luminance: h_buf[i * 3 + 2],
            };
        }
    }

    let c_len = env.get_array_length(curves_array).unwrap_or(0) as usize;
    if c_len > 0 {
        let mut c_buf = vec![0_f32; c_len];
        let _ = env.get_float_array_region(curves_array, 0, &mut c_buf);
        cfg.curves = parse_packed_curves(&c_buf);
    }

    cfg
}

fn parse_packed_curves(buf: &[f32]) -> RgbCurves {
    // Format: [mCount, rCount, gCount, bCount, x0,y0, x1,y1, ...]
    if buf.len() < 4 {
        return RgbCurves::identity();
    }
    let counts = [
        buf[0].max(0.0) as usize,
        buf[1].max(0.0) as usize,
        buf[2].max(0.0) as usize,
        buf[3].max(0.0) as usize,
    ];
    let mut cursor = 4_usize;
    let mut channels = Vec::with_capacity(4);
    for cnt in counts {
        let mut pts = Vec::with_capacity(cnt);
        for _ in 0..cnt {
            if cursor + 1 < buf.len() {
                pts.push(CurvePoint {
                    x: buf[cursor],
                    y: buf[cursor + 1],
                });
                cursor += 2;
            }
        }
        if pts.is_empty() {
            pts = vec![CurvePoint { x: 0.0, y: 0.0 }, CurvePoint { x: 1.0, y: 1.0 }];
        }
        channels.push(pts);
    }
    RgbCurves {
        master: channels.remove(0),
        red: channels.remove(0),
        green: channels.remove(0),
        blue: channels.remove(0),
    }
}
