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

       
       if ("control-01".equals(codigo)) {
            titulo = "Control 01 - Prestamos Activos vs Estado del Recurso";
            columnas = List.of("Prestamo / Usuario", "Recurso / Est. Rec.", "Observacion Control");
            sql = """
                    SELECT '#' || P.ID_PRESTAMO || ' - ' || NVL(U.NOMBRE, 'SIN USUARIO') AS PR_USR,
                           NVL(R.TITULO, 'SIN RECURSO')
                           || ' [' || UPPER(TRIM(NVL(R.ESTADO, 'SIN ESTADO'))) || ']' AS REC_EST,
                           CASE
                               WHEN UPPER(TRIM(NVL(R.ESTADO, ''))) IN ('DISPONIBLE', 'RESERVADO')
                                   THEN 'INCONSISTENCIA: PRESTAMO ABIERTO CON RECURSO ' || UPPER(TRIM(R.ESTADO))
                               ELSE 'OK: RECURSO EN ESTADO ' || UPPER(TRIM(NVL(R.ESTADO, 'SIN ESTADO')))
                           END AS OBSERVACION
                    FROM PRESTAMOS P
                    LEFT JOIN USUARIOS U ON P.ID_USUARIO = U.ID_USUARIO
                    LEFT JOIN RECURSOS R ON P.ID_RECURSO = R.ID_RECURSO
                    WHERE P.FECHA_DEVOLUCION_REAL IS NULL
                       OR UPPER(TRIM(NVL(P.ESTADO, ''))) IN ('ACTIVO', 'CON_RETRASO')
                    ORDER BY P.ID_PRESTAMO DESC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("PR_USR")),
                            String.valueOf(r.get("REC_EST")),
                            String.valueOf(r.get("OBSERVACION"))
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

       else if ("control-02".equals(codigo)) {
            titulo = "Control 02 - Prestamos con Fechas Inconsistentes";
            columnas = List.of("ID Prestamo", "Fechas (Lim / Real)", "Tipo Inconsistencia");
            sql = """
                    SELECT '#' || P.ID_PRESTAMO AS ID_PR,
                           'Lim: ' || NVL(TO_CHAR(P.FECHA_DEVOLUCION_LIMITE, 'YYYY-MM-DD'), 'NULL')
                           || ' | Real: ' || NVL(TO_CHAR(P.FECHA_DEVOLUCION_REAL, 'YYYY-MM-DD'), 'NULL') AS FECHAS_INFO,
                           CASE
                               WHEN P.FECHA_PRESTAMO IS NOT NULL
                                    AND P.FECHA_DEVOLUCION_LIMITE IS NOT NULL
                                    AND P.FECHA_DEVOLUCION_LIMITE < P.FECHA_PRESTAMO
                                   THEN 'LIMITE ANTERIOR AL PRESTAMO'
                               WHEN P.FECHA_PRESTAMO IS NOT NULL
                                    AND P.FECHA_DEVOLUCION_REAL IS NOT NULL
                                    AND P.FECHA_DEVOLUCION_REAL < P.FECHA_PRESTAMO
                                   THEN 'DEVOLUCION REAL ANTERIOR AL PRESTAMO'
                               WHEN P.FECHA_DEVOLUCION_REAL IS NOT NULL
                                    AND UPPER(TRIM(NVL(P.ESTADO, ''))) IN ('ACTIVO', 'CON_RETRASO')
                                   THEN 'TIENE FECHA REAL PERO ESTADO NO DEVUELTO'
                               ELSE 'REVISAR FECHAS'
                           END AS INCONSISTENCIA
                    FROM PRESTAMOS P
                    WHERE (P.FECHA_PRESTAMO IS NOT NULL AND P.FECHA_DEVOLUCION_LIMITE IS NOT NULL AND P.FECHA_DEVOLUCION_LIMITE < P.FECHA_PRESTAMO)
                       OR (P.FECHA_PRESTAMO IS NOT NULL AND P.FECHA_DEVOLUCION_REAL IS NOT NULL AND P.FECHA_DEVOLUCION_REAL < P.FECHA_PRESTAMO)
                       OR (P.FECHA_DEVOLUCION_REAL IS NOT NULL AND UPPER(TRIM(NVL(P.ESTADO, ''))) IN ('ACTIVO', 'CON_RETRASO'))
                    ORDER BY P.ID_PRESTAMO DESC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("ID_PR")),
                            String.valueOf(r.get("FECHAS_INFO")),
                            String.valueOf(r.get("INCONSISTENCIA"))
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

        else if ("control-03".equals(codigo)) {
            titulo = "Control 03 - Prestamos Vinculados a Reserva con Datos Cruzados";
            columnas = List.of("ID Prest. / Res.", "Usuario (P vs R)", "Recurso / Consistencia");
            sql = """
                    SELECT 'P#' || P.ID_PRESTAMO || ' / R#' || RV.ID_RESERVA AS IDS,
                           'P:' || NVL(UP.NOMBRE, '?') || ' vs R:' || NVL(URV.NOMBRE, '?') AS USR_COMP,
                           CASE
                               WHEN P.ID_USUARIO <> RV.ID_USUARIO AND P.ID_RECURSO <> RV.ID_RECURSO
                                   THEN 'DIFIERE USUARIO Y RECURSO'
                               WHEN P.ID_USUARIO <> RV.ID_USUARIO
                                   THEN 'DIFIERE USUARIO'
                               WHEN P.ID_RECURSO <> RV.ID_RECURSO
                                   THEN 'DIFIERE RECURSO'
                               ELSE 'COINCIDENTE'
                           END AS CONSISTENCIA
                    FROM PRESTAMOS P
                    INNER JOIN RESERVAS RV ON P.ID_RESERVA = RV.ID_RESERVA
                    LEFT JOIN USUARIOS UP ON P.ID_USUARIO = UP.ID_USUARIO
                    LEFT JOIN USUARIOS URV ON RV.ID_USUARIO = URV.ID_USUARIO
                    WHERE P.ID_USUARIO <> RV.ID_USUARIO
                       OR P.ID_RECURSO <> RV.ID_RECURSO
                    ORDER BY P.ID_PRESTAMO DESC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("IDS")),
                            String.valueOf(r.get("USR_COMP")),
                            String.valueOf(r.get("CONSISTENCIA"))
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

       else if ("control-04".equals(codigo)) {
            titulo = "Control 04 - Usuarios sin Correo Valido o sin Rol Asignado";
            columnas = List.of("Usuario", "Correo", "Control de Datos");
            sql = """
                    SELECT NVL(U.NOMBRE, 'SIN NOMBRE') AS USUARIO,
                           NVL(U.CORREO, 'SIN CORREO') AS CORREO,
                           CASE
                               WHEN U.CORREO IS NULL OR TRIM(U.CORREO) = ''
                                    OR INSTR(U.CORREO, '@') = 0
                                    OR INSTR(U.CORREO, '.', INSTR(U.CORREO, '@')) = 0
                                   THEN 'CORREO INVALIDO O FALTANTE'
                               WHEN U.ROL IS NULL OR TRIM(U.ROL) = ''
                                   THEN 'ROL FALTANTE'
                               ELSE 'OK'
                           END AS ESTADO_CONTROL
                    FROM USUARIOS U
                    WHERE U.CORREO IS NULL
                       OR TRIM(U.CORREO) = ''
                       OR INSTR(U.CORREO, '@') = 0
                       OR INSTR(U.CORREO, '.', INSTR(U.CORREO, '@')) = 0
                       OR U.ROL IS NULL
                       OR TRIM(U.ROL) = ''
                    ORDER BY U.ID_USUARIO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("CORREO")),
                            String.valueOf(r.get("ESTADO_CONTROL"))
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

        else if ("control-05".equals(codigo)) {
            titulo = "Control 05 - Recursos con Campos Incompletos o Estado Nulo";
            columnas = List.of("Recurso / ID", "Tipo / Autor-Cat.", "Campo Observado");
            sql = """
                    SELECT NVL(R.TITULO, 'SIN TITULO') || ' (#' || R.ID_RECURSO || ')' AS REC_ID,
                           NVL(R.TIPO, 'SIN TIPO') || ' / ' || NVL(R.AUTOR_CATEGORIA, 'SIN AUT/CAT') AS TIPO_AUT,
                           CASE
                               WHEN R.TITULO IS NULL OR TRIM(R.TITULO) = '' THEN 'FALTA TITULO'
                               WHEN R.TIPO IS NULL OR TRIM(R.TIPO) = '' THEN 'FALTA TIPO'
                               WHEN R.AUTOR_CATEGORIA IS NULL OR TRIM(R.AUTOR_CATEGORIA) = '' THEN 'FALTA AUTOR/CATEGORIA'
                               WHEN R.ESTADO IS NULL OR TRIM(R.ESTADO) = '' THEN 'FALTA ESTADO'
                               ELSE 'OK'
                           END AS CAMPO_OBS
                    FROM RECURSOS R
                    WHERE R.TITULO IS NULL OR TRIM(R.TITULO) = ''
                       OR R.TIPO IS NULL OR TRIM(R.TIPO) = ''
                       OR R.AUTOR_CATEGORIA IS NULL OR TRIM(R.AUTOR_CATEGORIA) = ''
                       OR R.ESTADO IS NULL OR TRIM(R.ESTADO) = ''
                    ORDER BY R.ID_RECURSO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("REC_ID")),
                            String.valueOf(r.get("TIPO_AUT")),
                            String.valueOf(r.get("CAMPO_OBS"))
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
        else if ("complejo-03".equals(codigo)) {
            titulo = "Complejo 03 - Prestamos sobre o bajo el Promedio por Usuario";
            columnas = List.of("Usuario", "Prestamos / Prom.", "Diferencia");
            sql = """
                    WITH CONTEO_USUARIO AS (
                        SELECT U.ID_USUARIO,
                               NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                               COUNT(P.ID_PRESTAMO) AS TOTAL_PRESTAMOS
                        FROM USUARIOS U
                        LEFT JOIN PRESTAMOS P ON U.ID_USUARIO = P.ID_USUARIO
                        GROUP BY U.ID_USUARIO, NVL(U.NOMBRE, 'SIN USUARIO')
                    ),
                    COMPARATIVA AS (
                        SELECT USUARIO,
                               TOTAL_PRESTAMOS,
                               ROUND(AVG(TOTAL_PRESTAMOS) OVER (), 2) AS PROMEDIO_GENERAL,
                               ROUND(TOTAL_PRESTAMOS - AVG(TOTAL_PRESTAMOS) OVER (), 2) AS DIFERENCIA
                        FROM CONTEO_USUARIO
                    )
                    SELECT USUARIO,
                           TOTAL_PRESTAMOS || ' (Prom: ' || PROMEDIO_GENERAL || ')' AS RESUMEN,
                           CASE
                               WHEN DIFERENCIA > 0 THEN '+' || DIFERENCIA || ' SOBRE PROM.'
                               WHEN DIFERENCIA < 0 THEN DIFERENCIA || ' BAJO PROM.'
                               ELSE 'EN EL PROMEDIO'
                           END AS ESTADO_DIF
                    FROM COMPARATIVA
                    ORDER BY TOTAL_PRESTAMOS DESC, USUARIO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("RESUMEN")),
                            String.valueOf(r.get("ESTADO_DIF"))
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

        else if ("complejo-04".equals(codigo)) {
            titulo = "Complejo 04 - Top 3 Recursos mas Prestados por Tipo";
            columnas = List.of("Tipo", "Recurso", "Ranking / Prestamos");
            sql = """
                    WITH PRESTAMOS_RECURSO AS (
                        SELECT UPPER(TRIM(NVL(R.TIPO, 'SIN TIPO'))) AS TIPO,
                               NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                               COUNT(P.ID_PRESTAMO) AS TOTAL_PRESTAMOS
                        FROM RECURSOS R
                        LEFT JOIN PRESTAMOS P ON R.ID_RECURSO = P.ID_RECURSO
                        GROUP BY UPPER(TRIM(NVL(R.TIPO, 'SIN TIPO'))),
                                 R.ID_RECURSO,
                                 NVL(R.TITULO, 'SIN RECURSO')
                    ),
                    RANKED AS (
                        SELECT TIPO,
                               RECURSO,
                               TOTAL_PRESTAMOS,
                               DENSE_RANK() OVER (
                                   PARTITION BY TIPO
                                   ORDER BY TOTAL_PRESTAMOS DESC, RECURSO ASC
                               ) AS POSICION
                        FROM PRESTAMOS_RECURSO
                    )
                    SELECT TIPO,
                           RECURSO,
                           'Top #' || POSICION || ' (' || TOTAL_PRESTAMOS || ')' AS DETALLE_RANK
                    FROM RANKED
                    WHERE POSICION <= 3
                    ORDER BY TIPO ASC, POSICION ASC, RECURSO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("TIPO")),
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("DETALLE_RANK"))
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

       else if ("complejo-05".equals(codigo)) {
            titulo = "Complejo 05 - Tasa de Conversion de Reservas por Usuario";
            columnas = List.of("Usuario", "Reservas / Prestamos", "Tasa Conversion");
            sql = """
                    WITH ACTIVIDAD_USR AS (
                        SELECT U.ID_USUARIO,
                               NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                               COUNT(DISTINCT RV.ID_RESERVA) AS TOTAL_RESERVAS,
                               COUNT(DISTINCT P.ID_PRESTAMO) AS TOTAL_PRESTAMOS
                        FROM USUARIOS U
                        LEFT JOIN RESERVAS RV ON U.ID_USUARIO = RV.ID_USUARIO
                        LEFT JOIN PRESTAMOS P ON RV.ID_RESERVA = P.ID_RESERVA
                        GROUP BY U.ID_USUARIO, NVL(U.NOMBRE, 'SIN USUARIO')
                    )
                    SELECT USUARIO,
                           TOTAL_RESERVAS || ' res / ' || TOTAL_PRESTAMOS || ' prest' AS RESUMEN,
                           CASE
                               WHEN TOTAL_RESERVAS = 0 THEN '0% (Sin reservas)'
                               ELSE ROUND((TOTAL_PRESTAMOS * 100.0) / TOTAL_RESERVAS, 1) || '%'
                           END AS TASA_CONV
                    FROM ACTIVIDAD_USR
                    ORDER BY TOTAL_RESERVAS DESC, TOTAL_PRESTAMOS DESC, USUARIO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("RESUMEN")),
                            String.valueOf(r.get("TASA_CONV"))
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

       else if ("complejo-06".equals(codigo)) {
            titulo = "Complejo 06 - Duracion Real vs Promedio del Tipo de Recurso";
            columnas = List.of("Recurso / Tipo", "Dias Duracion", "Vs Prom. Tipo");
            sql = """
                    WITH DURACIONES AS (
                        SELECT P.ID_PRESTAMO,
                               NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                               UPPER(TRIM(NVL(R.TIPO, 'SIN TIPO'))) AS TIPO,
                               ROUND(NVL(P.FECHA_DEVOLUCION_REAL, SYSDATE) - P.FECHA_PRESTAMO, 1) AS DIAS_DURACION
                        FROM PRESTAMOS P
                        INNER JOIN RECURSOS R ON P.ID_RECURSO = R.ID_RECURSO
                        WHERE P.FECHA_PRESTAMO IS NOT NULL
                    ),
                    COMPARADA AS (
                        SELECT RECURSO,
                               TIPO,
                               DIAS_DURACION,
                               ROUND(AVG(DIAS_DURACION) OVER (PARTITION BY TIPO), 1) AS PROM_TIPO
                        FROM DURACIONES
                    )
                    SELECT RECURSO || ' [' || TIPO || ']' AS RECURSO_TIPO,
                           DIAS_DURACION || ' d (Prom: ' || PROM_TIPO || 'd)' AS DIAS_INFO,
                           CASE
                               WHEN DIAS_DURACION - PROM_TIPO > 0
                                   THEN '+' || ROUND(DIAS_DURACION - PROM_TIPO, 1) || 'd sobre prom.'
                               WHEN DIAS_DURACION - PROM_TIPO < 0
                                   THEN ROUND(DIAS_DURACION - PROM_TIPO, 1) || 'd bajo prom.'
                               ELSE 'Igual al prom.'
                           END AS COMPARACION
                    FROM COMPARADA
                    ORDER BY DIAS_DURACION DESC, RECURSO_TIPO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("RECURSO_TIPO")),
                            String.valueOf(r.get("DIAS_INFO")),
                            String.valueOf(r.get("COMPARACION"))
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

       else if ("complejo-07".equals(codigo)) {
            titulo = "Complejo 07 - Usuarios Activos en Prestamos pero Sin Reservas";
            columnas = List.of("Usuario", "Rol / Correo", "Prestamos / Reservas");
            sql = """
                    SELECT NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                           UPPER(TRIM(NVL(U.ROL, 'SIN ROL')))
                           || ' - '
                           || NVL(U.CORREO, 'SIN CORREO') AS PERFIL,
                           (SELECT COUNT(*)
                            FROM PRESTAMOS P
                            WHERE P.ID_USUARIO = U.ID_USUARIO)
                           || ' prest / 0 res' AS RESUMEN_ACT
                    FROM USUARIOS U
                    WHERE EXISTS (
                        SELECT 1
                        FROM PRESTAMOS P
                        WHERE P.ID_USUARIO = U.ID_USUARIO
                    )
                    AND NOT EXISTS (
                        SELECT 1
                        FROM RESERVAS RV
                        WHERE RV.ID_USUARIO = U.ID_USUARIO
                    )
                    ORDER BY USUARIO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("PERFIL")),
                            String.valueOf(r.get("RESUMEN_ACT"))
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

       else if ("complejo-08".equals(codigo)) {
            titulo = "Complejo 08 - Indice de Rotacion y Demanda por Recurso";
            columnas = List.of("Recurso", "Prest. / Reservas", "Peso Demanda (%)");
            sql = """
                    WITH DEMANDA AS (
                        SELECT R.ID_RECURSO,
                               NVL(R.TITULO, 'SIN RECURSO') AS RECURSO,
                               COUNT(DISTINCT P.ID_PRESTAMO) AS TOTAL_PRESTAMOS,
                               COUNT(DISTINCT RV.ID_RESERVA) AS TOTAL_RESERVAS,
                               (COUNT(DISTINCT P.ID_PRESTAMO) + COUNT(DISTINCT RV.ID_RESERVA)) AS MOVIMIENTOS
                        FROM RECURSOS R
                        LEFT JOIN PRESTAMOS P ON R.ID_RECURSO = P.ID_RECURSO
                        LEFT JOIN RESERVAS RV ON R.ID_RECURSO = RV.ID_RECURSO
                        GROUP BY R.ID_RECURSO, NVL(R.TITULO, 'SIN RECURSO')
                    )
                    SELECT RECURSO,
                           TOTAL_PRESTAMOS || ' prest / ' || TOTAL_RESERVAS || ' res' AS MOV_DETALLE,
                           ROUND(
                               (MOVIMIENTOS * 100.0) / NULLIF(SUM(MOVIMIENTOS) OVER (), 0),
                               2
                           ) || '%' AS PESO_DEMANDA
                    FROM DEMANDA
                    ORDER BY MOVIMIENTOS DESC, TOTAL_PRESTAMOS DESC, RECURSO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("RECURSO")),
                            String.valueOf(r.get("MOV_DETALLE")),
                            String.valueOf(r.get("PESO_DEMANDA"))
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

       else if ("complejo-09".equals(codigo)) {
            titulo = "Complejo 09 - Historial de Retrasos y Puntualidad por Usuario";
            columnas = List.of("Usuario", "Total / Retrasados", "% Puntualidad");
            sql = """
                    WITH EVALUACION AS (
                        SELECT U.ID_USUARIO,
                               NVL(U.NOMBRE, 'SIN USUARIO') AS USUARIO,
                               COUNT(P.ID_PRESTAMO) AS TOTAL_PRESTAMOS,
                               SUM(
                                   CASE
                                       WHEN UPPER(TRIM(NVL(P.ESTADO, ''))) = 'CON_RETRASO'
                                            OR (
                                                P.FECHA_DEVOLUCION_LIMITE IS NOT NULL
                                                AND NVL(P.FECHA_DEVOLUCION_REAL, SYSDATE) > P.FECHA_DEVOLUCION_LIMITE
                                            )
                                           THEN 1
                                       ELSE 0
                                   END
                               ) AS RETRASADOS
                        FROM USUARIOS U
                        LEFT JOIN PRESTAMOS P ON U.ID_USUARIO = P.ID_USUARIO
                        GROUP BY U.ID_USUARIO, NVL(U.NOMBRE, 'SIN USUARIO')
                    )
                    SELECT USUARIO,
                           TOTAL_PRESTAMOS || ' tot / ' || NVL(RETRASADOS, 0) || ' retr' AS RESUMEN_RET,
                           CASE
                               WHEN TOTAL_PRESTAMOS = 0 THEN 'N/A'
                               ELSE ROUND(
                                   ((TOTAL_PRESTAMOS - NVL(RETRASADOS, 0)) * 100.0) / TOTAL_PRESTAMOS,
                                   1
                               ) || '%'
                           END AS PUNTUALIDAD
                    FROM EVALUACION
                    ORDER BY NVL(RETRASADOS, 0) DESC, TOTAL_PRESTAMOS DESC, USUARIO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("USUARIO")),
                            String.valueOf(r.get("RESUMEN_RET")),
                            String.valueOf(r.get("PUNTUALIDAD"))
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

        else if ("complejo-10".equals(codigo)) {
            titulo = "Complejo 10 - Resumen Ejecutivo Integral del Sistema";
            columnas = List.of("Indicador", "Valor Actual", "Detalle / Observacion");
            sql = """
                    SELECT 'Total Recursos Catalogados' AS INDICADOR,
                           TO_CHAR((SELECT COUNT(*) FROM RECURSOS)) AS VALOR,
                           'Disponibles: ' || (
                               SELECT COUNT(*)
                               FROM RECURSOS
                               WHERE UPPER(TRIM(NVL(ESTADO, ''))) = 'DISPONIBLE'
                           ) AS DETALLE
                    FROM DUAL
                    UNION ALL
                    SELECT 'Total Usuarios Registrados',
                           TO_CHAR((SELECT COUNT(*) FROM USUARIOS)),
                           'Con prestamos: ' || (
                               SELECT COUNT(DISTINCT ID_USUARIO) FROM PRESTAMOS
                           )
                    FROM DUAL
                    UNION ALL
                    SELECT 'Total Prestamos Registrados',
                           TO_CHAR((SELECT COUNT(*) FROM PRESTAMOS)),
                           'Vencidos/Retraso: ' || (
                               SELECT COUNT(*)
                               FROM PRESTAMOS
                               WHERE UPPER(TRIM(NVL(ESTADO, ''))) = 'CON_RETRASO'
                                  OR (
                                      FECHA_DEVOLUCION_LIMITE IS NOT NULL
                                      AND NVL(FECHA_DEVOLUCION_REAL, SYSDATE) > FECHA_DEVOLUCION_LIMITE
                                  )
                           )
                    FROM DUAL
                    UNION ALL
                    SELECT 'Total Reservas Registradas',
                           TO_CHAR((SELECT COUNT(*) FROM RESERVAS)),
                           'Convertidas en prestamo: ' || (
                               SELECT COUNT(DISTINCT ID_RESERVA)
                               FROM PRESTAMOS
                               WHERE ID_RESERVA IS NOT NULL
                           )
                    FROM DUAL
                    """;

            var rows = jdbcTemplate.queryForList(sql);
            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("INDICADOR")),
                            String.valueOf(r.get("VALOR")),
                            String.valueOf(r.get("DETALLE"))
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
        else if ("complejo-02".equals(codigo)) {
            titulo = "Complejo 02 - Acumulado Mensual y Variacion de Prestamos";
            columnas = List.of("Periodo", "Prestamos / Acumulado", "Var. vs Mes Ant.");
            sql = """
                    WITH MENSUAL AS (
                        SELECT TO_CHAR(FECHA_PRESTAMO, 'YYYY-MM') AS PERIODO,
                               COUNT(*) AS TOTAL_MES
                        FROM PRESTAMOS
                        WHERE FECHA_PRESTAMO IS NOT NULL
                        GROUP BY TO_CHAR(FECHA_PRESTAMO, 'YYYY-MM')
                    ),
                    CALCULADO AS (
                        SELECT PERIODO,
                               TOTAL_MES,
                               SUM(TOTAL_MES) OVER (ORDER BY PERIODO ASC) AS ACUMULADO,
                               LAG(TOTAL_MES) OVER (ORDER BY PERIODO ASC) AS MES_ANTERIOR
                        FROM MENSUAL
                    )
                    SELECT PERIODO,
                           TOTAL_MES || ' (Ac: ' || ACUMULADO || ')' AS PRESTAMOS_ACUM,
                           CASE
                               WHEN MES_ANTERIOR IS NULL THEN 'N/A'
                               WHEN TOTAL_MES - MES_ANTERIOR > 0
                                   THEN '+' || (TOTAL_MES - MES_ANTERIOR)
                               ELSE TO_CHAR(TOTAL_MES - MES_ANTERIOR)
                           END AS VARIACION
                    FROM CALCULADO
                    ORDER BY PERIODO DESC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("PERIODO")),
                            String.valueOf(r.get("PRESTAMOS_ACUM")),
                            String.valueOf(r.get("VARIACION"))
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
        else if ("complejo-01".equals(codigo)) {
            titulo = "Complejo 01 - Ranking y Participacion por Tipo de Recurso";
            columnas = List.of("Ranking / Tipo", "Total Prestamos", "% del Total");
            sql = """
                    WITH RESUMEN_TIPO AS (
                        SELECT UPPER(TRIM(NVL(R.TIPO, 'SIN TIPO'))) AS TIPO,
                               COUNT(P.ID_PRESTAMO) AS TOTAL_PRESTAMOS
                        FROM RECURSOS R
                        LEFT JOIN PRESTAMOS P ON R.ID_RECURSO = P.ID_RECURSO
                        GROUP BY UPPER(TRIM(NVL(R.TIPO, 'SIN TIPO')))
                    )
                    SELECT '#' || DENSE_RANK() OVER (ORDER BY TOTAL_PRESTAMOS DESC)
                           || ' - ' || TIPO AS RANKING_TIPO,
                           TOTAL_PRESTAMOS,
                           ROUND(
                               (TOTAL_PRESTAMOS * 100.0) / NULLIF(SUM(TOTAL_PRESTAMOS) OVER (), 0),
                               2
                           ) || '%' AS PORCENTAJE_TOTAL
                    FROM RESUMEN_TIPO
                    ORDER BY TOTAL_PRESTAMOS DESC, TIPO ASC
                    """;

            var rows = jdbcTemplate.queryForList(sql);

            List<List<String>> filas = rows.stream()
                    .map(r -> List.of(
                            String.valueOf(r.get("RANKING_TIPO")),
                            String.valueOf(r.get("TOTAL_PRESTAMOS")),
                            String.valueOf(r.get("PORCENTAJE_TOTAL"))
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
       else if ("especifico-10".equals(codigo)) {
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
                               WHEN UPPER(TRIM(NVL(P.ESTADO, ''))) = 'CON_RETRASO'
                                   THEN 'CON_RETRASO'
                               ELSE UPPER(TRIM(NVL(P.ESTADO, 'SIN ESTADO')))
                           END AS ESTADO
                    FROM PRESTAMOS P
                    INNER JOIN USUARIOS U ON P.ID_USUARIO = U.ID_USUARIO
                    INNER JOIN RECURSOS R ON P.ID_RECURSO = R.ID_RECURSO
                    WHERE UPPER(TRIM(NVL(P.ESTADO, ''))) = 'CON_RETRASO'
                       OR (
                           P.FECHA_DEVOLUCION_LIMITE IS NOT NULL
                           AND (
                               (P.FECHA_DEVOLUCION_REAL IS NULL AND P.FECHA_DEVOLUCION_LIMITE < SYSDATE)
                               OR (P.FECHA_DEVOLUCION_REAL > P.FECHA_DEVOLUCION_LIMITE)
                           )
                       )
                    ORDER BY P.FECHA_DEVOLUCION_LIMITE ASC NULLS LAST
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
