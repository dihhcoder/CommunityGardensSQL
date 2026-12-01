package com.garden.planting.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Report 3 query: planting effort per crop-variety code and establishment method. */
@Repository
public class CropEstablishmentRepository {

    public record Row(
            String cropCode,
            String cropName,
            String variety,
            String methodCode,
            String methodLabel,
            int batchCount,
            int distinctPlots,
            BigDecimal totalArea,
            BigDecimal averageArea) {
    }

    private final JdbcTemplate jdbc;

    public CropEstablishmentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Every qualifying batch contributes its area once, closed or ongoing, so
     * replanting the same space during the period counts again.
     */
    public List<Row> summarize(LocalDate from, LocalDate to, String cropCode, String methodCode,
                               String plotType, BigDecimal minArea) {
        StringBuilder sql = new StringBuilder("""
                SELECT c.crop_code, c.crop_name, c.variety, m.met_code, m.method,
                       COUNT(*) AS batch_count,
                       COUNT(DISTINCT a.plot_code) AS distinct_plots,
                       SUM(pl.plant_area) AS total_area,
                       AVG(pl.plant_area) AS average_area
                FROM PLANTS pl
                    JOIN ASSIGNMENTS a  ON a.assign_code = pl.assign_code
                    JOIN PLOTS p        ON p.plot_code = a.plot_code
                    JOIN TYPES_LOOKUP t ON t.type_code = p.type_code
                    JOIN CROPS c        ON c.crop_code = pl.crop_code
                    JOIN METHODS m      ON m.met_code = pl.met_code
                WHERE pl.plant_date BETWEEN ? AND ?
                """);
        List<Object> args = new ArrayList<>(List.of(Date.valueOf(from), Date.valueOf(to)));
        if (cropCode != null) {
            sql.append(" AND pl.crop_code = ?");
            args.add(cropCode);
        }
        if (methodCode != null) {
            sql.append(" AND pl.met_code = ?");
            args.add(methodCode);
        }
        if (plotType != null) {
            sql.append(" AND (p.type_code = ? OR UPPER(t.plot_type) = ?)");
            args.add(plotType);
            args.add(plotType);
        }
        sql.append("""
                 GROUP BY c.crop_code, c.crop_name, c.variety, m.met_code, m.method
                 HAVING SUM(pl.plant_area) >= ?
                 ORDER BY total_area DESC, c.crop_code, m.method
                """);
        args.add(minArea);
        return jdbc.query(sql.toString(), (rs, i) -> new Row(
                rs.getString("crop_code"),
                rs.getString("crop_name"),
                rs.getString("variety"),
                rs.getString("met_code"),
                rs.getString("method"),
                rs.getInt("batch_count"),
                rs.getInt("distinct_plots"),
                rs.getBigDecimal("total_area").setScale(2, RoundingMode.HALF_UP),
                rs.getBigDecimal("average_area").setScale(2, RoundingMode.HALF_UP)),
                args.toArray());
    }
}
