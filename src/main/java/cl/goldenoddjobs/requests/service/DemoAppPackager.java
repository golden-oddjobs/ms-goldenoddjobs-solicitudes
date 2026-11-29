package cl.goldenoddjobs.requests.service;

import cl.goldenoddjobs.requests.model.AppRequest;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Builds the demo "finished app" the requester downloads once the request is paid. */
@Component
public class DemoAppPackager {

    public String fileName(AppRequest request) {
        return "golden-oddjobs-solicitud-" + request.getId() + ".zip";
    }

    public byte[] build(AppRequest request) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            add(zip, "README.md", readme(request));
            add(zip, "app/index.html", html(request));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private void add(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private String readme(AppRequest request) {
        return "# " + request.getTitle() + "\n\n"
                + "Aplicación entregada a través de Golden-Oddjobs (solicitud #" + request.getId() + ").\n\n"
                + "- Tipo: " + nullToDash(request.getAppType()) + "\n"
                + "- Descripción: " + nullToDash(request.getDescription()) + "\n\n"
                + "Este archivo es una demo: representa el entregable final del desarrollador.\n";
    }

    private String html(AppRequest request) {
        String title = escape(request.getTitle());
        return "<!doctype html>\n<html lang=\"es\">\n<head><meta charset=\"utf-8\"><title>" + title + "</title></head>\n"
                + "<body>\n<h1>" + title + "</h1>\n<p>Tu app está lista. Entregada por Golden-Oddjobs.</p>\n</body>\n</html>\n";
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
