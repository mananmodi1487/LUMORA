use crate::image::{
    analyze_image_stats, apply_edge_aware_sharpen, apply_edge_preserving_denoise, is_skin_pixel,
    ImageStatsResult,
};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum ProfileKind {
    Original = 0,
    AdaptiveNatural = 1,
    CinematicPremium = 2,
    UltraVibrant = 3,
    Custom = 4,
}

impl ProfileKind {
    pub fn from_code(code: i32) -> Self {
        match code {
            0 => Self::Original,
            1 => Self::AdaptiveNatural,
            2 => Self::CinematicPremium,
            3 => Self::UltraVibrant,
            _ => Self::Custom,
        }
    }
}

#[derive(Clone, Copy, Debug)]
pub struct CurvePoint {
    pub x: f32,
    pub y: f32,
}

#[derive(Clone, Debug)]
pub struct RgbCurves {
    pub master: Vec<CurvePoint>,
    pub red: Vec<CurvePoint>,
    pub green: Vec<CurvePoint>,
    pub blue: Vec<CurvePoint>,
}

impl RgbCurves {
    pub fn identity() -> Self {
        let id = vec![CurvePoint { x: 0.0, y: 0.0 }, CurvePoint { x: 1.0, y: 1.0 }];
        Self {
            master: id.clone(),
            red: id.clone(),
            green: id.clone(),
            blue: id,
        }
    }
}

#[derive(Clone, Copy, Debug, Default)]
pub struct HslAdjustment {
    pub hue_shift: f32,
    pub saturation: f32,
    pub luminance: f32,
}

const HSL_CENTER_HUES: [f32; 8] = [0.0, 30.0, 58.0, 120.0, 175.0, 225.0, 275.0, 325.0];

#[derive(Clone, Debug)]
pub struct ColorGradeConfig {
    pub profile_kind: ProfileKind,
    pub intensity: f32,
    pub exposure_ev: f32,
    pub contrast: f32,
    pub highlights: f32,
    pub shadows: f32,
    pub whites: f32,
    pub blacks: f32,
    pub temperature: f32,
    pub tint: f32,
    pub vibrance: f32,
    pub saturation: f32,
    pub sharpness: f32,
    pub noise_reduction: f32,
    pub grain: f32,
    pub vignette: f32,
    pub shadow_tint_cool: f32,
    pub highlight_tint_warm: f32,
    pub hsl: [HslAdjustment; 8],
    pub curves: RgbCurves,
}

impl ColorGradeConfig {
    pub fn default_for(kind: ProfileKind, intensity: f32) -> Self {
        let k = intensity.clamp(0.0, 1.0);
        match kind {
            ProfileKind::Original => Self {
                profile_kind: ProfileKind::Original,
                intensity: 0.0,
                exposure_ev: 0.0,
                contrast: 0.0,
                highlights: 0.0,
                shadows: 0.0,
                whites: 0.0,
                blacks: 0.0,
                temperature: 0.0,
                tint: 0.0,
                vibrance: 0.0,
                saturation: 0.0,
                sharpness: 0.0,
                noise_reduction: 0.0,
                grain: 0.0,
                vignette: 0.0,
                shadow_tint_cool: 0.0,
                highlight_tint_warm: 0.0,
                hsl: [HslAdjustment::default(); 8],
                curves: RgbCurves::identity(),
            },
            ProfileKind::AdaptiveNatural => Self {
                profile_kind: ProfileKind::AdaptiveNatural,
                intensity: k,
                exposure_ev: 0.0,
                contrast: 0.06,
                highlights: -0.18,
                shadows: 0.16,
                whites: 0.04,
                blacks: 0.0,
                temperature: 0.0,
                tint: 0.0,
                vibrance: 0.14,
                saturation: 0.03,
                sharpness: 0.22,
                noise_reduction: 0.0,
                grain: 0.0,
                vignette: 0.0,
                shadow_tint_cool: 0.0,
                highlight_tint_warm: 0.0,
                hsl: [HslAdjustment::default(); 8],
                curves: RgbCurves::identity(),
            },
            ProfileKind::CinematicPremium => Self {
                profile_kind: ProfileKind::CinematicPremium,
                intensity: k,
                exposure_ev: 0.0,
                contrast: 0.22,
                highlights: -0.32,
                shadows: 0.14,
                whites: -0.04,
                blacks: -0.08,
                temperature: 0.06,
                tint: -0.02,
                vibrance: 0.12,
                saturation: -0.06,
                sharpness: 0.20,
                noise_reduction: 0.08,
                grain: 0.16,
                vignette: 0.24,
                shadow_tint_cool: 0.22,
                highlight_tint_warm: 0.18,
                hsl: [HslAdjustment::default(); 8],
                curves: RgbCurves {
                    master: vec![
                        CurvePoint { x: 0.0, y: 0.02 },
                        CurvePoint { x: 0.22, y: 0.19 },
                        CurvePoint { x: 0.78, y: 0.82 },
                        CurvePoint { x: 1.0, y: 0.98 },
                    ],
                    ..RgbCurves::identity()
                },
            },
            ProfileKind::UltraVibrant => Self {
                profile_kind: ProfileKind::UltraVibrant,
                intensity: k,
                exposure_ev: 0.05,
                contrast: 0.18,
                highlights: -0.15,
                shadows: 0.22,
                whites: 0.10,
                blacks: -0.04,
                temperature: 0.04,
                tint: 0.0,
                vibrance: 0.36,
                saturation: 0.18,
                sharpness: 0.28,
                noise_reduction: 0.04,
                grain: 0.0,
                vignette: 0.06,
                shadow_tint_cool: 0.0,
                highlight_tint_warm: 0.0,
                hsl: [HslAdjustment::default(); 8],
                curves: RgbCurves::identity(),
            },
            ProfileKind::Custom => Self {
                profile_kind: ProfileKind::Custom,
                intensity: k,
                exposure_ev: 0.0,
                contrast: 0.0,
                highlights: 0.0,
                shadows: 0.0,
                whites: 0.0,
                blacks: 0.0,
                temperature: 0.0,
                tint: 0.0,
                vibrance: 0.0,
                saturation: 0.0,
                sharpness: 0.0,
                noise_reduction: 0.0,
                grain: 0.0,
                vignette: 0.0,
                shadow_tint_cool: 0.0,
                highlight_tint_warm: 0.0,
                hsl: [HslAdjustment::default(); 8],
                curves: RgbCurves::identity(),
            },
        }
    }
}

pub fn compute_adaptive_natural_params(
    stats: &ImageStatsResult,
    intensity: f32,
    is_night: bool,
    is_portrait: bool,
    is_hdr: bool,
) -> ColorGradeConfig {
    let strength = intensity.clamp(0.0, 1.0);
    let target_luma = if is_night { 0.40 } else { 0.47 };
    let auto_ev = ((target_luma - stats.mean_luma) * 1.45).clamp(-0.65, 0.75) * strength;

    let base_hl = -0.16 - (stats.highlight_ratio * 1.6).clamp(0.0, 0.55);
    let highlights = (base_hl + if is_hdr { -0.16 } else { 0.0 }).clamp(-0.80, 0.0) * strength;

    let max_shadow = if is_night { 0.36 } else { 0.45 };
    let base_shadow = 0.10 + (stats.shadow_ratio * 0.85).clamp(0.0, max_shadow);
    let shadows = (base_shadow + if is_hdr { 0.15 } else { 0.0 }).clamp(0.0, 0.65) * strength;

    let temp_corr = ((stats.color_cast_r - stats.color_cast_b) * 0.25).clamp(-0.18, 0.18) * strength;
    let tint_corr = ((stats.color_cast_g - 1.0) * -0.20).clamp(-0.12, 0.12) * strength;
    let contrast_boost = ((0.72 - stats.dynamic_range_estimate) * 0.35).clamp(0.02, 0.22) * strength;

    let skin_atten = (1.0 - stats.skin_tone_ratio * 1.2).clamp(0.35, 1.0);
    let sat_def = (0.36 - stats.saturation_mean).clamp(-0.05, 0.20);
    let vibrance = ((0.14 + sat_def) * skin_atten).clamp(0.05, 0.30) * strength;

    let sharpness = if is_portrait {
        0.12 * strength
    } else if is_night {
        0.16 * strength
    } else {
        0.24 * strength
    };
    let noise_reduction = if is_night {
        0.48 * strength
    } else if stats.mean_luma < 0.22 {
        0.22 * strength
    } else {
        0.0
    };

    ColorGradeConfig {
        profile_kind: ProfileKind::AdaptiveNatural,
        intensity: strength,
        exposure_ev: auto_ev,
        contrast: contrast_boost,
        highlights,
        shadows,
        whites: if is_hdr { 0.06 * strength } else { 0.04 * strength },
        blacks: if is_night { -0.04 * strength } else { 0.0 },
        temperature: temp_corr,
        tint: tint_corr,
        vibrance,
        saturation: if is_portrait { 0.0 } else { 0.03 * strength },
        sharpness,
        noise_reduction,
        grain: 0.0,
        vignette: 0.0,
        shadow_tint_cool: 0.0,
        highlight_tint_warm: 0.0,
        hsl: [HslAdjustment::default(); 8],
        curves: RgbCurves::identity(),
    }
}

pub fn process_argb_buffer(
    source_pixels: &[i32],
    width: usize,
    height: usize,
    params: &ColorGradeConfig,
    preserve_input_stats: Option<&ImageStatsResult>,
) -> Vec<i32> {
    let mut working = source_pixels.to_vec();
    process_argb_buffer_in_place(&mut working, width, height, params, preserve_input_stats);
    working
}

pub fn process_argb_buffer_in_place(
    working: &mut Vec<i32>,
    width: usize,
    height: usize,
    params: &ColorGradeConfig,
    preserve_input_stats: Option<&ImageStatsResult>,
) {
    if working.is_empty() || width == 0 || height == 0 {
        return;
    }

    let has_hsl = params
        .hsl
        .iter()
        .any(|h| h.hue_shift.abs() > 0.2 || h.saturation.abs() > 0.01 || h.luminance.abs() > 0.01);

    if params.profile_kind == ProfileKind::Original
        || (params.intensity <= 0.001
            && params.exposure_ev == 0.0
            && params.contrast == 0.0
            && params.highlights == 0.0
            && params.shadows == 0.0
            && params.temperature == 0.0
            && params.tint == 0.0
            && params.vibrance == 0.0
            && params.saturation == 0.0
            && params.sharpness <= 0.01
            && params.grain <= 0.01
            && params.vignette <= 0.01
            && !has_hsl)
    {
        return;
    }

    let effective = resolve_effective_params(params, working, width, height, preserve_input_stats);

    if effective.noise_reduction > 0.04 {
        *working = apply_edge_preserving_denoise(working, width, height, effective.noise_reduction);
    }

    let master_lut = build_curve_lut(&effective.curves.master);
    let red_lut = build_curve_lut(&effective.curves.red);
    let green_lut = build_curve_lut(&effective.curves.green);
    let blue_lut = build_curve_lut(&effective.curves.blue);

    // Precompose per-channel curve LUT + master curve LUT into normalized f32 [0..1] LUTs
    let mut comp_r_lut = [0.0_f32; 256];
    let mut comp_g_lut = [0.0_f32; 256];
    let mut comp_b_lut = [0.0_f32; 256];
    for i in 0..256 {
        comp_r_lut[i] = master_lut[red_lut[i] as usize] as f32 / 255.0;
        comp_g_lut[i] = master_lut[green_lut[i] as usize] as f32 / 255.0;
        comp_b_lut[i] = master_lut[blue_lut[i] as usize] as f32 / 255.0;
    }

    let ev_gain = 2.0_f32.powf(effective.exposure_ev.clamp(-2.5, 2.5));
    let temp_shift = effective.temperature * 0.24;
    let tint_shift = effective.tint * 0.18;
    let r_gain = (1.0 + temp_shift + tint_shift * 0.35).clamp(0.6, 1.5);
    let g_gain = (1.0 - tint_shift * 0.65).clamp(0.6, 1.5);
    let b_gain = (1.0 - temp_shift + tint_shift * 0.35).clamp(0.6, 1.5);

    // Precompute 256-entry EV + WB + soft_clip LUTs (eliminates per-pixel exp() calls)
    let mut r_lin_lut = [0.0_f32; 256];
    let mut g_lin_lut = [0.0_f32; 256];
    let mut b_lin_lut = [0.0_f32; 256];
    for i in 0..256 {
        let base = i as f32 / 255.0 * ev_gain;
        r_lin_lut[i] = soft_clip(base * r_gain);
        g_lin_lut[i] = soft_clip(base * g_gain);
        b_lin_lut[i] = soft_clip(base * b_gain);
    }

    let eff_has_hsl = effective
        .hsl
        .iter()
        .any(|h| h.hue_shift.abs() > 0.2 || h.saturation.abs() > 0.01 || h.luminance.abs() > 0.01);
    let contrast_amount = effective.contrast * 0.55;
    let has_tone = effective.shadows != 0.0 || effective.highlights != 0.0;
    let has_bw = effective.blacks != 0.0 || effective.whites != 0.0;
    let has_split_tone = effective.shadow_tint_cool > 0.01 || effective.highlight_tint_warm > 0.01;
    let has_chroma = effective.vibrance != 0.0 || effective.saturation != 0.0;
    let needs_skin_check = effective.vibrance != 0.0 || effective.saturation > 0.0;
    let has_vignette = effective.vignette > 0.01;
    let has_grain = effective.grain > 0.01;

    let half_w = width as f32 * 0.5;
    let half_h = height as f32 * 0.5;
    let inv_max_r_sq = 1.0 / (half_w * half_w + half_h * half_h).max(1.0);

    for y in 0..height {
        let dy = y as f32 - half_h;
        let dy_sq = dy * dy;
        let row_offset = y * width;

        for x in 0..width {
            let idx = row_offset + x;
            let px = working[idx];
            let alpha = px & (0xFF00_0000_u32 as i32);
            let orig_r = ((px >> 16) & 0xFF) as usize;
            let orig_g = ((px >> 8) & 0xFF) as usize;
            let orig_b = (px & 0xFF) as usize;

            let mut r = r_lin_lut[orig_r];
            let mut g = g_lin_lut[orig_g];
            let mut b = b_lin_lut[orig_b];

            if has_tone {
                let luma = 0.2126 * r + 0.7152 * g + 0.0722 * b;
                let mut tone_gain = 1.0_f32;
                if effective.shadows != 0.0 {
                    tone_gain += effective.shadows * (1.0 - smoothstep(0.05, 0.52, luma)) * 0.65;
                }
                if effective.highlights != 0.0 {
                    tone_gain += effective.highlights * smoothstep(0.45, 0.96, luma) * 0.48;
                }
                r = (r * tone_gain).clamp(0.0, 1.0);
                g = (g * tone_gain).clamp(0.0, 1.0);
                b = (b * tone_gain).clamp(0.0, 1.0);
            }

            if has_bw {
                let black_off = effective.blacks * 0.06;
                let white_scale = 1.0 + effective.whites * 0.14;
                r = ((r + black_off) * white_scale).clamp(0.0, 1.0);
                g = ((g + black_off) * white_scale).clamp(0.0, 1.0);
                b = ((b + black_off) * white_scale).clamp(0.0, 1.0);
            }

            if contrast_amount != 0.0 {
                r = apply_s_curve(r, contrast_amount);
                g = apply_s_curve(g, contrast_amount);
                b = apply_s_curve(b, contrast_amount);
            }

            let ri = ((r * 255.0).round() as usize).min(255);
            let gi = ((g * 255.0).round() as usize).min(255);
            let bi = ((b * 255.0).round() as usize).min(255);
            r = comp_r_lut[ri];
            g = comp_g_lut[gi];
            b = comp_b_lut[bi];

            if has_split_tone {
                let post_luma = 0.2126 * r + 0.7152 * g + 0.0722 * b;
                let shadow_w = (1.0 - smoothstep(0.0, 0.42, post_luma)) * effective.shadow_tint_cool * 0.055;
                let high_w = smoothstep(0.55, 1.0, post_luma) * effective.highlight_tint_warm * 0.045;
                r = (r - shadow_w * 0.5 + high_w * 1.1).clamp(0.0, 1.0);
                g = (g + shadow_w * 0.15 + high_w * 0.45).clamp(0.0, 1.0);
                b = (b + shadow_w * 1.0 - high_w * 0.65).clamp(0.0, 1.0);
            }

            if has_chroma {
                let skin_prot = if needs_skin_check && is_skin_pixel(orig_r as i32, orig_g as i32, orig_b as i32) {
                    0.35
                } else {
                    1.0
                };
                let lum = 0.2126 * r + 0.7152 * g + 0.0722 * b;
                let c_max = r.max(g.max(b));
                let c_min = r.min(g.min(b));
                let sat = if c_max <= 0.0001 { 0.0 } else { (c_max - c_min) / c_max };
                let vib_scale = effective.vibrance * (1.0 - sat) * 1.35 * skin_prot;
                let sat_scale = effective.saturation * if effective.saturation > 0.0 { skin_prot } else { 1.0 };
                let chroma_mult = (1.0 + vib_scale + sat_scale).clamp(0.0, 2.2);
                r = (lum + (r - lum) * chroma_mult).clamp(0.0, 1.0);
                g = (lum + (g - lum) * chroma_mult).clamp(0.0, 1.0);
                b = (lum + (b - lum) * chroma_mult).clamp(0.0, 1.0);
            }

            if eff_has_hsl {
                let adjusted = apply_hsl_adjustments(r, g, b, &effective.hsl);
                r = adjusted[0];
                g = adjusted[1];
                b = adjusted[2];
            }

            if has_vignette {
                let dx = x as f32 - half_w;
                let dist_sq_norm = (dx * dx + dy_sq) * inv_max_r_sq;
                let vig = 1.0 - (effective.vignette * 0.58 * dist_sq_norm.powf(1.35));
                r *= vig;
                g *= vig;
                b *= vig;
            }

            if has_grain {
                let noise = deterministic_noise(x as i32, y as i32) * effective.grain * 0.065;
                r = (r + noise).clamp(0.0, 1.0);
                g = (g + noise).clamp(0.0, 1.0);
                b = (b + noise).clamp(0.0, 1.0);
            }

            let out_r = (r * 255.0).round().clamp(0.0, 255.0) as i32;
            let out_g = (g * 255.0).round().clamp(0.0, 255.0) as i32;
            let out_b = (b * 255.0).round().clamp(0.0, 255.0) as i32;
            working[idx] = alpha | (out_r << 16) | (out_g << 8) | out_b;
        }
    }

    if effective.sharpness > 0.02 {
        *working = apply_edge_aware_sharpen(working, width, height, effective.sharpness);
    }
}

pub fn compute_preview_color_matrix(
    params: &ColorGradeConfig,
    live_stats: Option<&ImageStatsResult>,
) -> [f32; 20] {
    if params.profile_kind == ProfileKind::Original || params.intensity <= 0.001 {
        return [
            1.0, 0.0, 0.0, 0.0, 0.0,
            0.0, 1.0, 0.0, 0.0, 0.0,
            0.0, 0.0, 1.0, 0.0, 0.0,
            0.0, 0.0, 0.0, 1.0, 0.0,
        ];
    }

    let resolved = match (params.profile_kind, live_stats) {
        (ProfileKind::AdaptiveNatural, Some(stats)) => {
            compute_adaptive_natural_params(stats, params.intensity, false, false, false)
        }
        _ => scale_preset_by_intensity(params),
    };

    let ev_scale = 2.0_f32.powf((resolved.exposure_ev * 0.7).clamp(-1.5, 1.5));
    let contrast = 1.0 + resolved.contrast * 0.35;
    let scale = ev_scale * contrast;
    let translate = (1.0 - contrast) * 127.5 + resolved.shadows * 10.0 + resolved.blacks * 8.0;

    let sat = (1.0 + resolved.saturation * 0.9 + resolved.vibrance * 0.45).clamp(0.0, 2.0);
    let inv_sat = 1.0 - sat;
    let r_lum = 0.2126 * inv_sat;
    let g_lum = 0.7152 * inv_sat;
    let b_lum = 0.0722 * inv_sat;

    let r_gain = (1.0 + resolved.temperature * 0.14 + resolved.tint * 0.05) * scale;
    let g_gain = (1.0 - resolved.tint * 0.09) * scale;
    let b_gain = (1.0 - resolved.temperature * 0.14 + resolved.tint * 0.05) * scale;

    let warm_off = resolved.highlight_tint_warm * 4.0;
    let cool_off = resolved.shadow_tint_cool * 4.0;

    [
        (r_lum + sat) * r_gain, g_lum * r_gain, b_lum * r_gain, 0.0, translate + warm_off,
        r_lum * g_gain, (g_lum + sat) * g_gain, b_lum * g_gain, 0.0, translate,
        r_lum * b_gain, g_lum * b_gain, (b_lum + sat) * b_gain, 0.0, translate + cool_off,
        0.0, 0.0, 0.0, 1.0, 0.0,
    ]
}

fn resolve_effective_params(
    params: &ColorGradeConfig,
    pixels: &[i32],
    width: usize,
    height: usize,
    preserve_stats: Option<&ImageStatsResult>,
) -> ColorGradeConfig {
    match params.profile_kind {
        ProfileKind::AdaptiveNatural => {
            let computed;
            let stats_ref = match preserve_stats {
                Some(s) => s,
                None => {
                    computed = analyze_image_stats(pixels, width, height);
                    &computed
                }
            };
            let mut adaptive = compute_adaptive_natural_params(stats_ref, params.intensity, false, false, false);
            adaptive.exposure_ev += params.exposure_ev;
            adaptive.contrast += (params.contrast - 0.06).clamp(-0.5, 0.5);
            adaptive.temperature += params.temperature;
            adaptive.tint += params.tint;
            adaptive.grain = params.grain;
            adaptive.vignette = params.vignette;
            adaptive.hsl = params.hsl;
            adaptive.curves = params.curves.clone();
            adaptive
        }
        ProfileKind::CinematicPremium | ProfileKind::UltraVibrant | ProfileKind::Custom => {
            scale_preset_by_intensity(params)
        }
        ProfileKind::Original => params.clone(),
    }
}

fn scale_preset_by_intensity(params: &ColorGradeConfig) -> ColorGradeConfig {
    let k = params.intensity.clamp(0.0, 1.5);
    let mut out = params.clone();
    out.contrast *= k;
    out.highlights *= k;
    out.shadows *= k;
    out.whites *= k;
    out.blacks *= k;
    out.temperature *= k;
    out.tint *= k;
    out.vibrance *= k;
    out.saturation *= k;
    out.shadow_tint_cool *= k;
    out.highlight_tint_warm *= k;
    out.vignette *= k;
    out
}

fn build_curve_lut(points: &[CurvePoint]) -> [u8; 256] {
    let mut sorted = if points.is_empty() {
        vec![CurvePoint { x: 0.0, y: 0.0 }, CurvePoint { x: 1.0, y: 1.0 }]
    } else {
        points.to_vec()
    };
    sorted.sort_by(|a, b| a.x.total_cmp(&b.x));

    let mut lut = [0_u8; 256];
    for (i, slot) in lut.iter_mut().enumerate() {
        let x = i as f32 / 255.0;
        let y = evaluate_piecewise_monotone(&sorted, x);
        *slot = (y * 255.0).round().clamp(0.0, 255.0) as u8;
    }
    lut
}

fn evaluate_piecewise_monotone(points: &[CurvePoint], x: f32) -> f32 {
    if x <= points[0].x {
        return points[0].y.clamp(0.0, 1.0);
    }
    let last = points[points.len() - 1];
    if x >= last.x {
        return last.y.clamp(0.0, 1.0);
    }
    for win in points.windows(2) {
        let p0 = win[0];
        let p1 = win[1];
        if x >= p0.x && x <= p1.x {
            let span = (p1.x - p0.x).max(0.0001);
            let t = (x - p0.x) / span;
            let smooth_t = t * t * (3.0 - 2.0 * t);
            return (p0.y + (p1.y - p0.y) * smooth_t).clamp(0.0, 1.0);
        }
    }
    x
}

fn apply_hsl_adjustments(r: f32, g: f32, b: f32, hsl: &[HslAdjustment; 8]) -> [f32; 3] {
    let c_max = r.max(g.max(b));
    let c_min = r.min(g.min(b));
    let delta = c_max - c_min;
    if delta < 0.0005 {
        return [r, g, b];
    }

    let mut hue = if (c_max - r).abs() < 1e-6 {
        60.0 * (((g - b) / delta) % 6.0)
    } else if (c_max - g).abs() < 1e-6 {
        60.0 * (((b - r) / delta) + 2.0)
    } else {
        60.0 * (((r - g) / delta) + 4.0)
    };
    if hue < 0.0 {
        hue += 360.0;
    }

    let lum = (c_max + c_min) * 0.5;
    let sat = delta / (1.0 - (2.0 * lum - 1.0).abs()).max(0.001);

    let mut total_h = 0.0_f32;
    let mut total_s = 0.0_f32;
    let mut total_l = 0.0_f32;

    for (idx, adj) in hsl.iter().enumerate() {
        if adj.hue_shift.abs() < 0.1 && adj.saturation.abs() < 0.005 && adj.luminance.abs() < 0.005 {
            continue;
        }
        let diff = (hue - HSL_CENTER_HUES[idx]).abs();
        let dist = diff.min(360.0 - diff);
        if dist < 42.0 {
            let w = 1.0 - (dist / 42.0);
            let smooth_w = w * w * (3.0 - 2.0 * w);
            total_h += adj.hue_shift * smooth_w;
            total_s += adj.saturation * smooth_w;
            total_l += adj.luminance * smooth_w;
        }
    }

    if total_h.abs() < 0.05 && total_s.abs() < 0.005 && total_l.abs() < 0.005 {
        return [r, g, b];
    }

    let new_h = ((hue + total_h) % 360.0 + 360.0) % 360.0;
    let new_s = (sat * (1.0 + total_s)).clamp(0.0, 1.0);
    let new_l = (lum + total_l * 0.30).clamp(0.0, 1.0);
    hsl_to_rgb(new_h, new_s, new_l)
}

fn hsl_to_rgb(h: f32, s: f32, l: f32) -> [f32; 3] {
    let c = (1.0 - (2.0 * l - 1.0).abs()) * s;
    let x = c * (1.0 - ((h / 60.0) % 2.0 - 1.0).abs());
    let m = l - c * 0.5;
    let (r1, g1, b1) = if h < 60.0 {
        (c, x, 0.0)
    } else if h < 120.0 {
        (x, c, 0.0)
    } else if h < 180.0 {
        (0.0, c, x)
    } else if h < 240.0 {
        (0.0, x, c)
    } else if h < 300.0 {
        (x, 0.0, c)
    } else {
        (c, 0.0, x)
    };
    [
        (r1 + m).clamp(0.0, 1.0),
        (g1 + m).clamp(0.0, 1.0),
        (b1 + m).clamp(0.0, 1.0),
    ]
}

#[inline]
fn apply_s_curve(x: f32, amount: f32) -> f32 {
    let centered = x - 0.5;
    let s = 0.5 + centered * (1.0 + amount * 0.75);
    let cubic = x * x * (3.0 - 2.0 * x);
    (s * (1.0 - amount * 0.45) + cubic * (amount * 0.45)).clamp(0.0, 1.0)
}

#[inline]
fn soft_clip(v: f32) -> f32 {
    if v <= 0.85 {
        v.max(0.0)
    } else {
        let excess = v - 0.85;
        (0.85 + 0.15 * (1.0 - (-excess * 4.5).exp())).clamp(0.0, 1.0)
    }
}

#[inline]
fn smoothstep(edge0: f32, edge1: f32, x: f32) -> f32 {
    let t = ((x - edge0) / (edge1 - edge0).max(0.0001)).clamp(0.0, 1.0);
    t * t * (3.0 - 2.0 * t)
}

#[inline]
fn deterministic_noise(x: i32, y: i32) -> f32 {
    let mut n = x.wrapping_mul(374_761_393).wrapping_add(y.wrapping_mul(668_265_263));
    n = (n ^ (n >> 13)).wrapping_mul(1_274_126_177);
    n ^= n >> 16;
    ((n & 0xFFFF) as f32 / 32_767.5) - 1.0
}
