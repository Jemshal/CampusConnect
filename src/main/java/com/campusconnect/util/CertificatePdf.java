package com.campusconnect.util;

import com.campusconnect.dto.Views.CertificateView;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Component;

@Component
public class CertificatePdf {
    private static final Color NAVY = new Color(25, 35, 66);
    private static final Color BLUE = new Color(55, 70, 135);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private final String baseUrl;
    private final ZoneId zone;

    public CertificatePdf(@Value("${campus.base-url}") String baseUrl, @Value("${campus.zone}") String zone) {
        this.baseUrl = baseUrl.replaceFirst("/+$", "");
        this.zone = ZoneId.of(zone);
    }

    public ResponseEntity<byte[]> download(CertificateView certificate) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("CampusConnect-" + certificate.code() + ".pdf").build().toString())
                .body(render(certificate));
    }

    public byte[] render(CertificateView value) {
        String verification = baseUrl + "/certificates/verify/" + value.code();
        BufferedImage page = new BufferedImage(1684, 1190, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = page.createGraphics();
        try {
            graphics.scale(2, 2);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, 842, 595);
            graphics.setColor(NAVY);
            graphics.fillRect(0, 0, 842, 15);
            graphics.fillRect(0, 580, 842, 15);
            graphics.setStroke(new BasicStroke(1.3f));
            graphics.setColor(BLUE);
            graphics.drawRoundRect(28, 35, 786, 525, 16, 16);
            center(graphics, "CAMPUSCONNECT", 93, 15, true);
            graphics.setColor(NAVY);
            center(graphics, "Certificate of Participation", 157, 35, true);
            center(graphics, "This certificate is presented to", 203, 15, false);
            center(graphics, value.recipient(), 268, 38, true);
            center(graphics, "for participating in", 307, 15, false);
            center(graphics, value.event(), 351, 25, true);
            center(graphics, value.department() + "  •  " + DATE.format(value.eventDate()), 390, 16, false);
            graphics.setColor(BLUE);
            graphics.drawLine(120, 430, 722, 430);
            center(graphics, "Issued by " + value.issuer() + " on " + DATE.format(value.issuedAt().atZone(zone)), 464, 15, false);
            center(graphics, "Certificate ID  " + value.code(), 492, 12, false);
            center(graphics, verification, 523, 11, false);
        } finally {
            graphics.dispose();
        }
        try (var image = new ByteArrayOutputStream()) {
            ImageIO.write(page, "jpeg", image);
            return pdf(image.toByteArray(), verification);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void center(Graphics2D graphics, String text, int y, int size, boolean bold) {
        Font font = new Font(Font.SANS_SERIF, bold ? Font.BOLD : Font.PLAIN, size);
        graphics.setFont(font);
        int width = graphics.getFontMetrics().stringWidth(text);
        if (width > 690) {
            graphics.setFont(font.deriveFont(size * 690f / width));
            width = graphics.getFontMetrics().stringWidth(text);
        }
        graphics.drawString(text, (842 - width) / 2, y);
    }

    private static byte[] pdf(byte[] image, String url) {
        var out = new ByteArrayOutputStream();
        write(out, "%PDF-1.4\n");
        int[] offsets = new int[7];
        object(out, offsets, 1, "<< /Type /Catalog /Pages 2 0 R >>");
        object(out, offsets, 2, "<< /Type /Pages /Kids [3 0 R] /Count 1 >>");
        object(out, offsets, 3, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 842 595] "
                + "/Resources << /XObject << /Certificate 4 0 R >> >> /Contents 5 0 R /Annots [6 0 R] >>");
        stream(out, offsets, 4, "/Type /XObject /Subtype /Image /Width 1684 /Height 1190 /ColorSpace /DeviceRGB "
                + "/BitsPerComponent 8 /Filter /DCTDecode", image);
        stream(out, offsets, 5, "", "q 842 0 0 595 0 0 cm /Certificate Do Q".getBytes(StandardCharsets.US_ASCII));
        String escaped = url.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
        object(out, offsets, 6, "<< /Type /Annot /Subtype /Link /Rect [75 56 767 91] /Border [0 0 0] "
                + "/A << /S /URI /URI (" + escaped + ") >> >>");
        int crossReference = out.size();
        write(out, "xref\n0 7\n0000000000 65535 f \n");
        for (int i = 1; i < offsets.length; i++) write(out, String.format(Locale.ROOT, "%010d 00000 n \n", offsets[i]));
        write(out, "trailer\n<< /Size 7 /Root 1 0 R >>\nstartxref\n" + crossReference + "\n%%EOF\n");
        return out.toByteArray();
    }

    private static void object(ByteArrayOutputStream out, int[] offsets, int number, String body) {
        offsets[number] = out.size();
        write(out, number + " 0 obj\n" + body + "\nendobj\n");
    }

    private static void stream(ByteArrayOutputStream out, int[] offsets, int number, String terms, byte[] stream) {
        offsets[number] = out.size();
        write(out, number + " 0 obj\n<< " + terms + " /Length " + stream.length + " >>\nstream\n");
        out.writeBytes(stream);
        write(out, "\nendstream\nendobj\n");
    }

    private static void write(ByteArrayOutputStream out, String content) {
        out.writeBytes(content.getBytes(StandardCharsets.US_ASCII));
    }
}
