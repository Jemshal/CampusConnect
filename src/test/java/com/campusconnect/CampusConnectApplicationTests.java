package com.campusconnect;

import static org.junit.jupiter.api.Assertions.*;
import com.campusconnect.dto.Forms.Signup;
import com.campusconnect.dto.Views.CertificateView;
import com.campusconnect.util.CertificatePdf;
import com.campusconnect.util.QrImage;
import jakarta.validation.Validation;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.Base64;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class CampusConnectApplicationTests {
    @Test
    void registrationFieldsAreValidated() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var invalid = new Signup("", "not-an-email", "short", "", 0L);
            var fields = factory.getValidator().validate(invalid).stream()
                    .map(error -> error.getPropertyPath().toString()).collect(java.util.stream.Collectors.toSet());
            assertEquals(java.util.Set.of("name", "email", "password", "confirmPassword", "departmentId"), fields);
        }
    }

    @Test
    void qrPngHasExpectedDimensionsAndQuietZone() throws Exception {
        String url = "http://localhost:8080/check-in/12?token=campus";
        String data = QrImage.dataUrl(url);
        assertTrue(data.startsWith("data:image/png;base64,"));
        var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(data.split(",", 2)[1])));
        assertEquals(342, image.getWidth());
        assertEquals(342, image.getHeight());
        assertEquals(0xffffff, image.getRGB(0, 0) & 0xffffff);
        assertEquals(0, image.getRGB(25, 25) & 0xffffff);
    }

    @Test
    void certificateHasAValidCrossReferenceAndVerificationLink() {
        String code = "3f9bef54-74cb-462d-ab7f-65f66c56d1f9";
        var certificate = new CertificateView(code, "Maya Joseph", "Campus Workshop", LocalDate.of(2026, 12, 30),
                "Computer Science", "Organizer", Instant.parse("2026-12-30T10:30:00Z"));
        byte[] bytes = new CertificatePdf("http://localhost:8080", "Asia/Kolkata").render(certificate);
        String pdf = new String(bytes, StandardCharsets.ISO_8859_1);
        assertTrue(pdf.startsWith("%PDF-1.4"));
        assertTrue(pdf.contains("/URI (http://localhost:8080/certificates/verify/" + code + ")"));
        int pointer = pdf.lastIndexOf("startxref\n") + "startxref\n".length();
        int xref = Integer.parseInt(pdf.substring(pointer, pdf.indexOf('\n', pointer)));
        assertTrue(pdf.substring(xref).startsWith("xref\n0 7"));
    }
}
