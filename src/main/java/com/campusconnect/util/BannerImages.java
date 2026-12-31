package com.campusconnect.util;

import com.campusconnect.entity.EventBanner;
import static com.campusconnect.exception.CampusException.invalid;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import org.springframework.web.multipart.MultipartFile;

public final class BannerImages {
    private BannerImages() {}

    public static EventBanner decode(MultipartFile file) {
        if (file.isEmpty() || file.getSize() > 5_242_880) throw invalid("Upload a PNG or JPEG of up to 5 MB.");
        try (var bytes = file.getInputStream(); var input = ImageIO.createImageInputStream(bytes)) {
            if (input == null) throw invalid("The banner could not be read.");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw invalid("Upload a PNG or JPEG image.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!List.of("jpeg", "png").contains(format)) throw invalid("Upload a PNG or JPEG image.");
                if (reader.getWidth(0) > 4096 || reader.getHeight(0) > 4096) {
                    throw invalid("Banner dimensions must be at most 4096 × 4096.");
                }
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                ImageIO.write(reader.read(0), format, output);
                if (output.size() > 5_242_880) throw invalid("The processed banner exceeds 5 MB.");
                EventBanner banner = new EventBanner();
                banner.id = UUID.randomUUID() + (format.equals("jpeg") ? ".jpg" : ".png");
                banner.mediaType = "image/" + format;
                banner.contents = output.toByteArray();
                return banner;
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException exception) {
            throw invalid("The banner could not be read.");
        }
    }
}
