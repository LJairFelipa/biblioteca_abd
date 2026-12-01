package com.example.demo.controller;

import com.example.demo.service.ReportePdfService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Controller
public class ReporteController {

    private final ReportePdfService reportePdfService;
    private final JdbcTemplate jdbcTemplate;

    public ReporteController(ReportePdfService reportePdfService, JdbcTemplate jdbcTemplate) {
        this.reportePdfService = reportePdfService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/reportes")
    public String vistaReportes() {
        return "reportes";
    }

    @GetMapping("/reportes/pdf")
    public ResponseEntity<byte[]> generarReportePdf(
            @RequestParam(name = "codigo", defaultValue = "basico-01") String codigo,
            @RequestParam(name = "download", defaultValue = "false") boolean download) {

        String titulo;
        List<String> columnas;
        String sql;
        String col1Alias;
        String col2Alias;

        if ("basico-02".equals(codigo)) {
            titulo = "Basico 02 - Cantidad de Recursos por Categoria";
            columnas = List.of("Categoria", "Total Recursos");
            col1Alias = "CATEGORIA";
            col2Alias = "TOTAL";
            sql = """
                    SELECT UPPER(TRIM(NVL(CATEGORIA, 'SIN CATEGORIA'))) AS CATEGORIA,
                           COUNT(*) AS TOTAL
                    FROM RECURSOS
                    GROUP BY UPPER(TRIM(NVL(CATEGORIA, 'SIN CATEGORIA')))
                    ORDER BY TOTAL DESC
                    """;
        } else {
            codigo = "basico-01";
            titulo = "Basico 01 - Cantidad de Recursos por Estado";
            columnas = List.of("Estado", "Total Recursos");
            col1Alias = "ESTADO";
            col2Alias = "TOTAL";
            sql = """
                    SELECT NVL(ESTADO, 'SIN ESTADO') AS ESTADO,
                           COUNT(*) AS TOTAL
                    FROM RECURSOS
                    GROUP BY NVL(ESTADO, 'SIN ESTADO')
                    ORDER BY TOTAL DESC
                    """;
        }

        var rows = jdbcTemplate.queryForList(sql);

        String k1 = col1Alias;
        String k2 = col2Alias;
        List<List<String>> filas = rows.stream()
                .map(r -> List.of(
                        String.valueOf(r.get(k1)),
                        String.valueOf(r.get(k2))
                ))
                .toList();

        byte[] pdfBytes = reportePdfService.generarPdfTabla(titulo, columnas, filas);

        String disposicion = download
                ? "attachment; filename=\"" + codigo + ".pdf\""
                : "inline; filename=\"" + codigo + ".pdf\"";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion)
                .body(pdfBytes);
    }
}
