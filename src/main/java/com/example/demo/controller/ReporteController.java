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

      
       if ("especifico-10".equals(codigo)) {
            titulo = "Especifico 10 - Ranking de Usuarios por Prestamos y Recursos";
            columnas = List.of("Usuario", "Total Prestamos", "Recursos Distintos");
            sql = """
                    SELECT NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                           COUNT(P.ID_PRESTAMO) AS TOTAL_PRESTAMOS,
                           COUNT(DISTINCT P.ID_RECURSO) AS RECURSOS_DISTINTOS
                    FROM USUARIOS U
                    LEFT JOIN PRESTAMOS P ON U.ID_USUARIO = P.ID_USUARIO
                    GROUP BY U.ID_USUARIO, NVL(U.NOMBRE, 'SIN USUARIO')
                    ORDER BY TOTAL_PRESTAMOS DESC, RECURSOS_DISTINTOS DESC, USUARIO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("TOTAL_PRESTAMOS")),
                            String.valueOf(r.get("RECURSOS_DISTINTOS"))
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
        else if ("especifico-09".equals(codigo)) {
            titulo = "Especifico 09 - Conversión de Reservas a Préstamos";
            columnas = List.of("ID Reserva", "Fecha / Estado Reserva", "Resultado");
            sql = """
                    SELECT TO_CHAR(RV.ID_RESERVA) AS ID_RESERVA,
                           NVL(TO_CHAR(RV.FECHA_RESERVA, 'YYYY-MM-DD'), 'SIN FECHA')
                           || ' - '
                           || UPPER(TRIM(NVL(RV.ESTADO, 'SIN ESTADO'))) AS INFO_RESERVA,
                           CASE
                               WHEN P.ID_PRESTAMO IS NOT NULL
                                   THEN 'CONVERTIDA (PRÉSTAMO #' || P.ID_PRESTAMO || ')'
                               ELSE 'SIN PRÉSTAMO ASOCIADO'
                           END AS RESULTADO
                    FROM RESERVAS RV
                    LEFT JOIN PRESTAMOS P ON RV.ID_RESERVA = P.ID_RESERVA
                    ORDER BY RV.FECHA_RESERVA DESC, RV.ID_RESERVA DESC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("ID_RESERVA")),
                            String.valueOf(r.get("INFO_RESERVA")),
                            String.valueOf(r.get("RESULTADO"))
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
        else if ("especifico-08".equals(codigo)) {
            titulo = "Especifico 08 - Recursos sin Historial de Prestamos";
            columnas = List.of("Recurso", "Tipo", "Estado Actual");
            sql = """
                    SELECT NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                           UPPER(TRIM(NVL(R.TIPO, 'SIN TIPO'))) AS TIPO,
                           UPPER(TRIM(NVL(R.ESTADO, 'SIN ESTADO'))) AS ESTADO
                    FROM RECURSOS R
                    LEFT JOIN PRESTAMOS P ON R.ID_RECURSO = P.ID_RECURSO
                    WHERE P.ID_PRESTAMO IS NULL
                    ORDER BY R.TITULO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("TIPO")),
                            String.valueOf(r.get("ESTADO"))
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
        else if ("especifico-07".equals(codigo)) {
            titulo = "Especifico 07 - Días de Duración o Retraso por Préstamo";
            columnas = List.of("Usuario", "Recurso", "Días / Estado");
            sql = """
                    SELECT NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                           NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                           CASE
                               WHEN P.FECHA_DEVOLUCION_LIMITE IS NOT NULL
                                    AND NVL(P.FECHA_DEVOLUCION_REAL, SYSDATE) > P.FECHA_DEVOLUCION_LIMITE
                                   THEN ROUND(NVL(P.FECHA_DEVOLUCION_REAL, SYSDATE) - P.FECHA_DEVOLUCION_LIMITE, 1)
                                        || ' DÍAS ATRASO (' || UPPER(TRIM(NVL(P.ESTADO, 'SIN ESTADO'))) || ')'
                               WHEN P.FECHA_PRESTAMO IS NOT NULL
                                   THEN ROUND(NVL(P.FECHA_DEVOLUCION_REAL, SYSDATE) - P.FECHA_PRESTAMO, 1)
                                        || ' DÍAS DURACIÓN (' || UPPER(TRIM(NVL(P.ESTADO, 'SIN ESTADO'))) || ')'
                               ELSE UPPER(TRIM(NVL(P.ESTADO, 'SIN ESTADO')))
                           END AS DETALLE_DIAS
                    FROM PRESTAMOS P
                    INNER JOIN USUARIOS U ON P.ID_USUARIO = U.ID_USUARIO
                    INNER JOIN RECURSOS R ON P.ID_RECURSO = R.ID_RECURSO
                    ORDER BY P.FECHA_PRESTAMO DESC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("DETALLE_DIAS"))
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
        else if ("especifico-06".equals(codigo)) {
            titulo = "Especifico 06 - Demanda por Recurso (Reservas y Prestamos)";
            columnas = List.of("Recurso", "Total Reservas", "Total Prestamos");
            sql = """
                    SELECT NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                           COUNT(DISTINCT RV.ID_RESERVA) AS TOTAL_RESERVAS,
                           COUNT(DISTINCT P.ID_PRESTAMO) AS TOTAL_PRESTAMOS
                    FROM RECURSOS R
                    LEFT JOIN RESERVAS RV ON R.ID_RECURSO = RV.ID_RECURSO
                    LEFT JOIN PRESTAMOS P ON R.ID_RECURSO = P.ID_RECURSO
                    GROUP BY R.ID_RECURSO, NVL(R.TITULO, 'SIN RECURSO')
                    ORDER BY TOTAL_PRESTAMOS DESC, TOTAL_RESERVAS DESC, RECURSO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("TOTAL_RESERVAS")),
                            String.valueOf(r.get("TOTAL_PRESTAMOS"))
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
        else if ("especifico-05".equals(codigo)) {
            titulo = "Especifico 05 - Actividad por Usuario (Prestamos y Reservas)";
            columnas = List.of("Usuario", "Total Prestamos", "Total Reservas");
            sql = """
                    SELECT NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                           COUNT(DISTINCT P.ID_PRESTAMO) AS TOTAL_PRESTAMOS,
                           COUNT(DISTINCT RV.ID_RESERVA) AS TOTAL_RESERVAS
                    FROM USUARIOS U
                    LEFT JOIN PRESTAMOS P ON U.ID_USUARIO = P.ID_USUARIO
                    LEFT JOIN RESERVAS RV ON U.ID_USUARIO = RV.ID_USUARIO
                    GROUP BY U.ID_USUARIO, NVL(U.NOMBRE, 'SIN USUARIO')
                    ORDER BY TOTAL_PRESTAMOS DESC, TOTAL_RESERVAS DESC, USUARIO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("TOTAL_PRESTAMOS")),
                            String.valueOf(r.get("TOTAL_RESERVAS"))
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
        else if ("especifico-04".equals(codigo)) {
            titulo = "Especifico 04 - Reservas por Usuario y Recurso";
            columnas = List.of("Usuario", "Recurso", "Fecha y Estado");
            sql = """
                    SELECT NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                           NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                           NVL(TO_CHAR(RV.FECHA_RESERVA, 'YYYY-MM-DD'), 'SIN FECHA')
                           || ' - '
                           || UPPER(TRIM(NVL(RV.ESTADO, 'SIN ESTADO'))) AS DETALLE_RESERVA
                    FROM RESERVAS RV
                    INNER JOIN USUARIOS U ON RV.ID_USUARIO = U.ID_USUARIO
                    INNER JOIN RECURSOS R ON RV.ID_RECURSO = R.ID_RECURSO
                    ORDER BY RV.FECHA_RESERVA DESC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("DETALLE_RESERVA"))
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
        else if ("especifico-03".equals(codigo)) {
            titulo = "Especifico 03 - Recursos mas Prestados";
            columnas = List.of("Recurso", "Tipo", "Total Prestamos");
            sql = """
                    SELECT NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                           UPPER(TRIM(NVL(R.TIPO, 'SIN TIPO'))) AS TIPO,
                           COUNT(P.ID_PRESTAMO) AS TOTAL_PRESTAMOS
                    FROM RECURSOS R
                    LEFT JOIN PRESTAMOS P ON R.ID_RECURSO = P.ID_RECURSO
                    GROUP BY R.ID_RECURSO,
                             NVL(R.TITULO, 'SIN RECURSO'),
                             UPPER(TRIM(NVL(R.TIPO, 'SIN TIPO')))
                    ORDER BY TOTAL_PRESTAMOS DESC, RECURSO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("TIPO")),
                            String.valueOf(r.get("TOTAL_PRESTAMOS"))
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
        else if ("especifico-02".equals(codigo)) {
            titulo = "Especifico 02 - Prestamos Vencidos o Fuera de Plazo";
            columnas = List.of("Usuario", "Recurso", "Estado");
            sql = """
                    SELECT NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                           NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                           CASE
                               WHEN P.FECHA_DEVOLUCION_REAL IS NULL AND P.FECHA_DEVOLUCION_LIMITE < SYSDATE
                                   THEN 'VENCIDO SIN DEVOLVER'
                               WHEN P.FECHA_DEVOLUCION_REAL > P.FECHA_DEVOLUCION_LIMITE
                                   THEN 'DEVUELTO TARDE'
                               ELSE UPPER(TRIM(NVL(P.ESTADO, 'SIN ESTADO')))
                           END AS ESTADO
                    FROM PRESTAMOS P
                    INNER JOIN USUARIOS U ON P.ID_USUARIO = U.ID_USUARIO
                    INNER JOIN RECURSOS R ON P.ID_RECURSO = R.ID_RECURSO
                    WHERE P.FECHA_DEVOLUCION_LIMITE IS NOT NULL
                      AND (
                          (P.FECHA_DEVOLUCION_REAL IS NULL AND P.FECHA_DEVOLUCION_LIMITE < SYSDATE)
                          OR (P.FECHA_DEVOLUCION_REAL > P.FECHA_DEVOLUCION_LIMITE)
                      )
                    ORDER BY P.FECHA_DEVOLUCION_LIMITE ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("ESTADO"))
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
        else if ("especifico-01".equals(codigo)) {
            titulo = "Especifico 01 - Detalle de Prestamos por Usuario y Recurso";
            columnas = List.of("Usuario", "Recurso", "Estado Prestamo");
            col1Alias = "USUARIO";
            col2Alias = "RECURSO";
            sql = """
                    SELECT NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                           NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                           UPPER(TRIM(NVL(P.ESTADO, 'SIN ESTADO'))) AS ESTADO
                    FROM PRESTAMOS P
                    INNER JOIN USUARIOS U ON P.ID_USUARIO = U.ID_USUARIO
                    INNER JOIN RECURSOS R ON P.ID_RECURSO = R.ID_RECURSO
                    ORDER BY P.FECHA_PRESTAMO DESC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("ESTADO"))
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
        else if ("basico-10".equals(codigo)) {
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
