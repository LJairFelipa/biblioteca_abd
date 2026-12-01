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

      if ("basico-10".equals(codigo)) {
            titulo = "Basico 10 - Prestamos por Dia de la Semana";
            columnas = List.of("Dia de la Semana", "Total Prestamos");
            col1Alias = "DIA_SEMANA";
            col2Alias = "TOTAL";
            sql = """
                    SELECT NVL(UPPER(TRIM(TO_CHAR(FECHA_PRESTAMO, 'FMDay', 'NLS_DATE_LANGUAGE=SPANISH'))), 'SIN FECHA') AS DIA_SEMANA,
                           COUNT(*) AS TOTAL
                    FROM PRESTAMOS
                    GROUP BY NVL(UPPER(TRIM(TO_CHAR(FECHA_PRESTAMO, 'FMDay', 'NLS_DATE_LANGUAGE=SPANISH'))), 'SIN FECHA')
                    ORDER BY TOTAL DESC
                    """;
        } else if ("basico-09".equals(codigo)) {
            titulo = "Basico 09 - Promedio de Dias por Estado de Prestamo";
            columnas = List.of("Estado Prestamo", "Promedio Dias");
            col1Alias = "ESTADO";
            col2Alias = "PROM_DIAS";
            sql = """
                    SELECT UPPER(TRIM(NVL(ESTADO, 'SIN ESTADO'))) AS ESTADO,
                           ROUND(AVG(NVL(FECHA_DEVOLUCION_REAL, SYSDATE) - FECHA_PRESTAMO), 2) AS PROM_DIAS
                    FROM PRESTAMOS
                    WHERE FECHA_PRESTAMO IS NOT NULL
                    GROUP BY UPPER(TRIM(NVL(ESTADO, 'SIN ESTADO')))
                    ORDER BY PROM_DIAS DESC
                    """;
        } else if ("basico-08".equals(codigo)) {
            titulo = "Basico 08 - Reservas Registradas por Mes";
            columnas = List.of("Periodo (YYYY-MM)", "Total Reservas");
            col1Alias = "PERIODO";
            col2Alias = "TOTAL";
            sql = """
                    SELECT NVL(TO_CHAR(FECHA_RESERVA, 'YYYY-MM'), 'SIN FECHA') AS PERIODO,
                           COUNT(*) AS TOTAL
                    FROM RESERVAS
                    GROUP BY NVL(TO_CHAR(FECHA_RESERVA, 'YYYY-MM'), 'SIN FECHA')
                    ORDER BY PERIODO DESC
                    """;
        } else if ("basico-07".equals(codigo)) {
            titulo = "Basico 07 - Cantidad de Recursos por Autor o Categoria";
            columnas = List.of("Autor / Categoria", "Total Recursos");
            col1Alias = "AUTOR_CATEGORIA";
            col2Alias = "TOTAL";
            sql = """
                    SELECT UPPER(TRIM(NVL(AUTOR_CATEGORIA, 'SIN AUTOR/CATEGORIA'))) AS AUTOR_CATEGORIA,
                           COUNT(*) AS TOTAL
                    FROM RECURSOS
                    GROUP BY UPPER(TRIM(NVL(AUTOR_CATEGORIA, 'SIN AUTOR/CATEGORIA')))
                    ORDER BY TOTAL DESC
                    """;
        } else if ("basico-06".equals(codigo)) {
            titulo = "Basico 06 - Cantidad de Usuarios por Rol";
            columnas = List.of("Rol", "Total Usuarios");
            col1Alias = "ROL";
            col2Alias = "TOTAL";
            sql = """
                    SELECT UPPER(TRIM(NVL(ROL, 'SIN ROL'))) AS ROL,
                           COUNT(*) AS TOTAL
                    FROM USUARIOS
                    GROUP BY UPPER(TRIM(NVL(ROL, 'SIN ROL')))
                    ORDER BY TOTAL DESC
                    """;
        } else if ("basico-05".equals(codigo)) {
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
