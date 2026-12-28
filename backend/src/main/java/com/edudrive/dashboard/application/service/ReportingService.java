package com.edudrive.dashboard.application.service;

import com.edudrive.fleet.domain.port.FleetInventory;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.stereotype.Service;

/** Produit les exports de flotte et d'activité aux formats CSV, PDF et XLSX. */
@Service
public class ReportingService {
    private final FleetInventory fleet;
    public ReportingService(FleetInventory fleet) { this.fleet = fleet; }
    /** Construit un export CSV des fiches de la flotte. */
    public byte[] fleetCsv() {
        var rows = new ArrayList<List<String>>();
        rows.add(List.of("Immatriculation", "Marque", "Modèle", "Kilométrage", "Statut", "Fin assurance", "Fin contrôle"));
        for (var v : fleet.snapshot()) rows.add(List.of(v.registration(), v.make(), v.model(),
            "" + v.odometerKm(), v.status().name(), v.insuranceUntil().toString(), v.inspectionUntil().toString()));
        return csv(rows);
    }
    /** Sélectionne le format demandé pour les lignes du rapport d'activité. */
    public byte[] export(DashboardService.Activity a, String format) {
        var rows = new ArrayList<List<String>>();
        rows.add(List.of("Date", "Leçons", "Terminées", "Absences", "Annulées"));
        for (var d : a.days()) rows.add(List.of(d.date().toString(), ""+d.lessons(), ""+d.completed(), ""+d.absent(), ""+d.cancelled()));
        return switch (format.toLowerCase(Locale.ROOT)) {
            case "csv" -> csv(rows);
            case "xlsx" -> xlsx(rows);
            case "pdf" -> pdf(a, rows);
            default -> throw new IllegalArgumentException("Format attendu : csv, xlsx ou pdf.");
        };
    }
    /** Convertit les lignes en champs CSV avec échappement des guillemets. */
    private byte[] csv(List<List<String>> rows) {
        var b = new StringBuilder();
        for (var row : rows) {
            b.append(String.join(",", row.stream().map(s -> {
                String value = !s.isEmpty() && "=+@-".indexOf(s.charAt(0)) >= 0 ? "'" + s : s;
                return "\"" + value.replace("\"", "\"\"") + "\"";
            }).toList())).append("\r\n");
        }
        return b.toString().getBytes(StandardCharsets.UTF_8);
    }
    private String xml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
    /** Construit le classeur et sa feuille à partir des lignes du rapport. */
    private byte[] xlsx(List<List<String>> rows) {
        try {
            var bytes = new ByteArrayOutputStream();
            try (var zip = new ZipOutputStream(bytes)) {
                entry(zip, "[Content_Types].xml", "<?xml version=\"1.0\" encoding=\"UTF-8\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>");
                entry(zip, "_rels/.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
                entry(zip, "xl/workbook.xml", "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets><sheet name=\"Activite\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
                entry(zip, "xl/_rels/workbook.xml.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>");
                var sheet = new StringBuilder("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>");
                for (var row : rows) {
                    sheet.append("<row>");
                    for (var cell : row) sheet.append("<c t=\"inlineStr\"><is><t>").append(xml(cell)).append("</t></is></c>");
                    sheet.append("</row>");
                }
                entry(zip, "xl/worksheets/sheet1.xml", sheet.append("</sheetData></worksheet>").toString());
            }
            return bytes.toByteArray();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
    private void entry(ZipOutputStream z, String name, String content) throws IOException {
        z.putNextEntry(new ZipEntry(name)); z.write(content.getBytes(StandardCharsets.UTF_8)); z.closeEntry();
    }
    /** Répartit les lignes du rapport sur des pages PDF. */
    private byte[] pdf(DashboardService.Activity a, List<List<String>> rows) {
        var lines = new ArrayList<String>();
        lines.add("EduDrive - Activite du " + a.from() + " au " + a.to());
        lines.add("Minutes dispensees : " + a.deliveredMinutes() + " | Absences : " + a.absent());
        for (var row : rows) lines.add(String.join(" | ", row));
        int pages = (lines.size() + 44) / 45;
        var objects = new ArrayList<String>();
        objects.add("<< /Type /Catalog /Pages 2 0 R >>");
        var kids = new StringBuilder();
        for (int i=0;i<pages;i++) kids.append(4 + 2*i).append(" 0 R ");
        objects.add("<< /Type /Pages /Count " + pages + " /Kids [" + kids + "] >>");
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        for (int i=0;i<pages;i++) {
            int streamId = 5 + 2*i;
            objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 3 0 R >> >> /Contents " + streamId + " 0 R >>");
            var stream = new StringBuilder("BT /F1 10 Tf 40 800 Td 16 TL ");
            for (var line : lines.subList(i*45, Math.min(lines.size(), (i+1)*45))) {
                String ascii = java.text.Normalizer.normalize(line, java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "").replaceAll("[^ -~]", "?").replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
                stream.append("(").append(ascii).append(") Tj T* ");
            }
            stream.append("ET");
            objects.add("<< /Length " + stream.length() + " >>\nstream\n" + stream + "\nendstream");
        }
        var out = new StringBuilder("%PDF-1.4\n");
        var offsets = new ArrayList<Integer>(); offsets.add(0);
        for (int i=0;i<objects.size();i++) {
            offsets.add(out.length()); out.append(i+1).append(" 0 obj\n").append(objects.get(i)).append("\nendobj\n");
        }
        int xref = out.length();
        out.append("xref\n0 ").append(offsets.size()).append("\n0000000000 65535 f \n");
        for (int i=1;i<offsets.size();i++) out.append(String.format(Locale.ROOT, "%010d 00000 n \n", offsets.get(i)));
        out.append("trailer\n<< /Size ").append(offsets.size()).append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        return out.toString().getBytes(StandardCharsets.US_ASCII);
    }
}
