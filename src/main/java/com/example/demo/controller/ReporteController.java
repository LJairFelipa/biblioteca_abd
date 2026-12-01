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

       if ("basico-05".equals(codigo)) {
            titulo = "Basico 05 - Cantidad de Reservas por Estado";
            columnas = List.of("Estado Reserva", "Total Reservas");
            col1Alias = "ESTADO";
            col2Alias = "TOTAL";
            sql = """
                    SELECT UPPER(TRIM(NVL(ESTADO, 'SIN ESTADO'))) AS ESTADO,
                           COUNT(*) AS TOTAL
                    FROM RESERVAS
                    GROUP BY UPPER(TRIM(NVL(ESTADO, 'SIN ESTADO')))
                    ORDER BY TOTAL DESC
                    """;
        } else if ("basico-04".equals(codigo)) {
            titulo = "Basico 04 - Cantidad de Prestamos por Estado";
            columnas = List.of("Estado Prestamo", "Total Prestamos");
            col1Alias = "ESTADO";
            col2Alias = "TOTAL";
            sql = """
                    SELECT UPPER(TRIM(NVL(ESTADO, 'SIN ESTADO'))) AS ESTADO,
                           COUNT(*) AS TOTAL
                    FROM PRESTAMOS
                    GROUP BY UPPER(TRIM(NVL(ESTADO, 'SIN ESTADO')))
                    ORDER BY TOTAL DESC
                    """;
        } else if ("basico-03".equals(codigo)) {
            titulo = "Basico 03 - Prestamos Registrados por Mes";
            columnas = List.of("Periodo (YYYY-MM)", "Total Prestamos");
            col1Alias = "PERIODO";
            col2Alias = "TOTAL";
            sql = """
                    SELECT NVL(TO_CHAR(FECHA_PRESTAMO, 'YYYY-MM'), 'SIN FECHA') AS PERIODO,
                           COUNT(*) AS TOTAL
                    FROM PRESTAMOS
                    GROUP BY NVL(TO_CHAR(FECHA_PRESTAMO, 'YYYY-MM'), 'SIN FECHA')
                    ORDER BY PERIODO DESC
                    """;
        } else if ("basico-02".equals(codigo)) {
            titulo = "Basico 02 - Cantidad de Recursos por Tipo";
            columnas = List.of("Tipo", "Total Recursos");
            col1Alias = "TIPO";
            col2Alias = "TOTAL";
            sql = """
                    SELECT UPPER(TRIM(NVL(TIPO, 'SIN TIPO'))) AS TIPO,
                           COUNT(*) AS TOTAL
                    FROM RECURSOS
                    GROUP BY UPPER(TRIM(NVL(TIPO, 'SIN TIPO')))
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
