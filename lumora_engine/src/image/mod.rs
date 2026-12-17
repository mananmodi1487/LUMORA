#[derive(Clone, Debug)]
pub struct ImageStatsResult {
    pub mean_luma: f32,
    pub shadow_ratio: f32,
    pub highlight_ratio: f32,
    pub dynamic_range_estimate: f32,
    pub color_cast_r: f32,
    pub color_cast_g: f32,
    pub color_cast_b: f32,
    pub saturation_mean: f32,
    pub skin_tone_ratio: f32,
    pub histogram_luma: [i32; 64],
    pub histogram_r: [i32; 64],
    pub histogram_g: [i32; 64],
    pub histogram_b: [i32; 64],
}

impl Default for ImageStatsResult {
    fn default() -> Self {
        Self {
            mean_luma: 0.5,
            shadow_ratio: 0.0,
            highlight_ratio: 0.0,
            dynamic_range_estimate: 0.5,
            color_cast_r: 1.0,
            color_cast_g: 1.0,
            color_cast_b: 1.0,
            saturation_mean: 0.3,
            skin_tone_ratio: 0.0,
            histogram_luma: [0; 64],
            histogram_r: [0; 64],
            histogram_g: [0; 64],
            histogram_b: [0; 64],
        }
    }
}

#[inline]
pub fn is_skin_pixel(r: i32, g: i32, b: i32) -> bool {
    let rf = r as f32;
    let gf = g as f32;
    let bf = b as f32;
    let cb = 128.0 - 0.168736 * rf - 0.331264 * gf + 0.5 * bf;
    let cr = 128.0 + 0.5 * rf - 0.418688 * gf - 0.081312 * bf;
    r > 60 && g > 40 && b > 20 && r > g && r > b && (77.0..=127.0).contains(&cb) && (133.0..=173.0).contains(&cr)
}

#[inline]
fn luma_of(px: i32) -> f32 {
    let r = ((px >> 16) & 0xFF) as f32;
    let g = ((px >> 8) & 0xFF) as f32;
    let b = (px & 0xFF) as f32;
    0.2126 * r + 0.7152 * g + 0.0722 * b
}

pub fn analyze_image_stats(argb_pixels: &[i32], width: usize, height: usize) -> ImageStatsResult {
    if argb_pixels.is_empty() || width == 0 || height == 0 {
        return ImageStatsResult::default();
    }

    let mut hist_luma = [0_i32; 64];
    let mut hist_r = [0_i32; 64];
    let mut hist_g = [0_i32; 64];
    let mut hist_b = [0_i32; 64];

    let step = (argb_pixels.len() / 16_384).max(1);
    let mut count: i32 = 0;
    let mut sum_luma: f64 = 0.0;
    let mut shadow_count: i32 = 0;
    let mut highlight_count: i32 = 0;
    let mut sum_r: f64 = 0.0;
    let mut sum_g: f64 = 0.0;
    let mut sum_b: f64 = 0.0;
    let mut sum_sat: f64 = 0.0;
    let mut skin_count: i32 = 0;

    let mut i = 0_usize;
    while i < argb_pixels.len() {
        let px = argb_pixels[i];
        let r = (px >> 16) & 0xFF;
        let g = (px >> 8) & 0xFF;
        let b = px & 0xFF;

        let luma = (0.2126 * r as f32 + 0.7152 * g as f32 + 0.0722 * b as f32) / 255.0;
        let max_c = r.max(g.max(b));
        let min_c = r.min(g.min(b));
        let sat = if max_c == 0 {
            0.0
        } else {
            (max_c - min_c) as f32 / max_c as f32
        };

        let l_bin = ((luma * 63.0).round() as usize).min(63);
        hist_luma[l_bin] += 1;
        hist_r[((r * 63) / 255) as usize] += 1;
        hist_g[((g * 63) / 255) as usize] += 1;
        hist_b[((b * 63) / 255) as usize] += 1;

        sum_luma += luma as f64;
        sum_r += r as f64;
        sum_g += g as f64;
        sum_b += b as f64;
        sum_sat += sat as f64;

        if luma < 0.14 {
            shadow_count += 1;
        }
        if luma > 0.88 {
            highlight_count += 1;
        }
        if is_skin_pixel(r, g, b) {
            skin_count += 1;
        }

        count += 1;
        i += step;
    }

    if count == 0 {
        return ImageStatsResult::default();
    }

    let c_f = count as f32;
    let mean_luma = (sum_luma / count as f64) as f32;
    let avg_r = ((sum_r / count as f64) as f32).max(1.0);
    let avg_g = ((sum_g / count as f64) as f32).max(1.0);
    let avg_b = ((sum_b / count as f64) as f32).max(1.0);
    let avg_gray = (avg_r + avg_g + avg_b) / 3.0;

    let mut acc = 0_i32;
    let mut p02_bin = 0_usize;
    let mut p98_bin = 63_usize;
    let low_target = (c_f * 0.02) as i32;
    let high_target = (c_f * 0.98) as i32;
    let mut found_low = false;

    for (bin, &val) in hist_luma.iter().enumerate() {
        acc += val;
        if !found_low && acc >= low_target {
            p02_bin = bin;
            found_low = true;
        }
        if acc >= high_target {
            p98_bin = bin;
            break;
        }
    }

    let dynamic_range = (((p98_bin as f32 - p02_bin as f32) / 63.0)).clamp(0.05, 1.0);

    ImageStatsResult {
        mean_luma,
        shadow_ratio: shadow_count as f32 / c_f,
        highlight_ratio: highlight_count as f32 / c_f,
        dynamic_range_estimate: dynamic_range,
        color_cast_r: avg_gray / avg_r,
        color_cast_g: avg_gray / avg_g,
        color_cast_b: avg_gray / avg_b,
        saturation_mean: (sum_sat / count as f64) as f32,
        skin_tone_ratio: skin_count as f32 / c_f,
        histogram_luma: hist_luma,
        histogram_r: hist_r,
        histogram_g: hist_g,
        histogram_b: hist_b,
    }
}

pub fn apply_edge_preserving_denoise(
    src: &[i32],
    width: usize,
    height: usize,
    amount: f32,
) -> Vec<i32> {
    let mut out = src.to_vec();
    if width < 3 || height < 3 {
        return out;
    }
    let strength = amount.clamp(0.0, 1.0);
    let threshold = (18.0 + strength * 28.0) * 3.0;
    let blend = 0.25 + strength * 0.55;

    for y in 1..(height - 1) {
        let row = y * width;
        for x in 1..(width - 1) {
            let idx = row + x;
            let c = src[idx];
            let cr = (c >> 16) & 0xFF;
            let cg = (c >> 8) & 0xFF;
            let cb = c & 0xFF;

            let mut sum_r = cr as f32;
            let mut sum_g = cg as f32;
            let mut sum_b = cb as f32;
            let mut w_sum = 1.0_f32;

            for dy in -1_isize..=1 {
                let n_row = ((y as isize + dy) as usize) * width;
                for dx in -1_isize..=1 {
                    if dx == 0 && dy == 0 {
                        continue;
                    }
                    let np = src[(n_row as isize + x as isize + dx) as usize];
                    let nr = (np >> 16) & 0xFF;
                    let ng = (np >> 8) & 0xFF;
                    let nb = np & 0xFF;
                    let diff = ((nr - cr).abs() + (ng - cg).abs() + (nb - cb).abs()) as f32;
                    if diff < threshold {
                        let w = 1.0 - (diff / threshold);
                        sum_r += nr as f32 * w;
                        sum_g += ng as f32 * w;
                        sum_b += nb as f32 * w;
                        w_sum += w;
                    }
                }
            }

            let out_r = (cr as f32 * (1.0 - blend) + (sum_r / w_sum) * blend)
                .round()
                .clamp(0.0, 255.0) as i32;
            let out_g = (cg as f32 * (1.0 - blend) + (sum_g / w_sum) * blend)
                .round()
                .clamp(0.0, 255.0) as i32;
            let out_b = (cb as f32 * (1.0 - blend) + (sum_b / w_sum) * blend)
                .round()
                .clamp(0.0, 255.0) as i32;
            out[idx] = (c & 0xFF00_0000_u32 as i32) | (out_r << 16) | (out_g << 8) | out_b;
        }
    }
    out
}

pub fn apply_edge_aware_sharpen(
    src: &[i32],
    width: usize,
    height: usize,
    amount: f32,
) -> Vec<i32> {
    let mut out = src.to_vec();
    if width < 3 || height < 3 {
        return out;
    }
    let gain = amount.clamp(0.0, 1.0) * 0.85;

    for y in 1..(height - 1) {
        let row = y * width;
        for x in 1..(width - 1) {
            let idx = row + x;
            let c = src[idx];
            let cr = (c >> 16) & 0xFF;
            let cg = (c >> 8) & 0xFF;
            let cb = c & 0xFF;
            let c_luma = 0.2126 * cr as f32 + 0.7152 * cg as f32 + 0.0722 * cb as f32;

            let avg_luma = (luma_of(src[idx - 1])
                + luma_of(src[idx + 1])
                + luma_of(src[idx - width])
                + luma_of(src[idx + width]))
                * 0.25;
            let detail = c_luma - avg_luma;
            if detail.abs() > 3.5 {
                let delta = (detail * gain).clamp(-24.0, 24.0);
                let out_r = (cr as f32 + delta).round().clamp(0.0, 255.0) as i32;
                let out_g = (cg as f32 + delta).round().clamp(0.0, 255.0) as i32;
                let out_b = (cb as f32 + delta).round().clamp(0.0, 255.0) as i32;
                out[idx] = (c & 0xFF00_0000_u32 as i32) | (out_r << 16) | (out_g << 8) | out_b;
            }
        }
    }
    out
}
