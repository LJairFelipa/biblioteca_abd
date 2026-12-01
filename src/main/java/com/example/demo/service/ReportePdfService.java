package com.example.demo.service;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.List;

@Service
public class ReportePdfService {

    public byte[] generarPdfTabla(String titulo, List<String> columnas, List<List<String>> filas) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4);
            PdfWriter.getInstance(document, out);
            document.open();

            Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            Paragraph pTitulo = new Paragraph(titulo, fontTitulo);
            pTitulo.setSpacingAfter(14);
            document.add(pTitulo);

            PdfPTable table = new PdfPTable(columnas.size());
            table.setWidthPercentage(100);

            Font fontHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
            for (String col : columnas) {
                PdfPCell cell = new PdfPCell(new Phrase(col, fontHeader));
                table.addCell(cell);
            }

            Font fontBody = FontFactory.getFont(FontFactory.HELVETICA, 10);
            for (List<String> fila : filas) {
                for (String valor : fila) {
                    table.addCell(new Phrase(valor != null ? valor : "", fontBody));
                }
            }

            document.add(table);
            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error al generar el PDF", e);
        }
    }
}
