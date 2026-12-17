pub mod color;
pub mod ffi;
pub mod image;

#[cfg(test)]
mod tests {
    use crate::color::{
        compute_adaptive_natural_params, compute_preview_color_matrix, process_argb_buffer,
        ColorGradeConfig, CurvePoint, HslAdjustment, ProfileKind, RgbCurves,
    };
    use crate::image::analyze_image_stats;

    fn argb(r: u8, g: u8, b: u8) -> i32 {
        (0xFF_u32 << 24 | (r as u32) << 16 | (g as u32) << 8 | (b as u32)) as i32
    }

    #[test]
    fn analyzes_dark_and_bright_histograms_and_stats() {
        let dark = vec![argb(14, 18, 22); 100];
        let stats = analyze_image_stats(&dark, 10, 10);
        assert!(stats.mean_luma < 0.15);
        assert!(stats.shadow_ratio > 0.9);
        assert_eq!(stats.histogram_luma.iter().sum::<i32>(), 100);

        let bright = vec![argb(245, 240, 236); 100];
        let b_stats = analyze_image_stats(&bright, 10, 10);
        assert!(b_stats.mean_luma > 0.9);
        assert!(b_stats.highlight_ratio > 0.9);
    }

    #[test]
    fn adaptive_natural_lifts_shadows_and_preserves_determinism() {
        let src: Vec<i32> = (0..64)
            .map(|i| argb((20 + i * 2) as u8, (18 + i * 2) as u8, (16 + i) as u8))
            .collect();
        let stats = analyze_image_stats(&src, 8, 8);
        let cfg = compute_adaptive_natural_params(&stats, 1.0, false, false, false);
        assert!(cfg.shadows > 0.05);

        let out1 = process_argb_buffer(&src, 8, 8, &cfg, Some(&stats));
        let out2 = process_argb_buffer(&src, 8, 8, &cfg, Some(&stats));
        assert_eq!(out1, out2);
    }

    #[test]
    fn original_profile_is_bit_exact() {
        let src: Vec<i32> = (0..64)
            .map(|i| argb((i * 3) as u8, (i * 2) as u8, (255 - i * 3) as u8))
            .collect();
        let cfg = ColorGradeConfig::default_for(ProfileKind::Original, 1.0);
        let out = process_argb_buffer(&src, 8, 8, &cfg, None);
        assert_eq!(src, out);
    }

    #[test]
    fn cinematic_vibrant_hsl_and_curves_produce_distinct_outputs() {
        let src: Vec<i32> = (0..64)
            .map(|i| {
                let v = (45 + i * 2).min(255) as u8;
                argb(v, (v as f32 * 0.78) as u8, (v as f32 * 0.55) as u8)
            })
            .collect();
        let cin = ColorGradeConfig::default_for(ProfileKind::CinematicPremium, 0.9);
        let vib = ColorGradeConfig::default_for(ProfileKind::UltraVibrant, 0.9);

        let out_cin = process_argb_buffer(&src, 8, 8, &cin, None);
        let out_vib = process_argb_buffer(&src, 8, 8, &vib, None);
        assert_ne!(out_cin, out_vib);

        let mut custom = ColorGradeConfig::default_for(ProfileKind::Custom, 1.0);
        custom.hsl[1] = HslAdjustment {
            hue_shift: -12.0,
            saturation: 0.25,
            luminance: 0.1,
        };
        custom.curves = RgbCurves {
            master: vec![
                CurvePoint { x: 0.0, y: 0.02 },
                CurvePoint { x: 0.5, y: 0.62 },
                CurvePoint { x: 1.0, y: 0.98 },
            ],
            ..RgbCurves::identity()
        };
        let out_custom = process_argb_buffer(&src, 8, 8, &custom, None);
        assert_ne!(out_custom, src);

        let matrix = compute_preview_color_matrix(&cin, None);
        assert_eq!(matrix[18], 1.0);
    }
}
