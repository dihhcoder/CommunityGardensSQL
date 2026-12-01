package com.garden.planting.lookup;

import com.garden.planting.lookup.Lookups.Crop;
import com.garden.planting.lookup.Lookups.Detail;
import com.garden.planting.lookup.Lookups.Method;
import com.garden.planting.lookup.Lookups.PlotType;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class LookupRepository {

    private static final RowMapper<Crop> CROP = (rs, i) ->
            new Crop(rs.getString("crop_code"), rs.getString("crop_name"), rs.getString("variety"));

    private static final RowMapper<Method> METHOD = (rs, i) ->
            new Method(rs.getString("met_code"), rs.getString("method"),
                    rs.getString("met_desc"), rs.getString("met_guide"));

    private static final RowMapper<PlotType> PLOT_TYPE = (rs, i) ->
            new PlotType(rs.getString("type_code"), rs.getString("plot_type"), rs.getString("plot_desc"));

    private final JdbcTemplate jdbc;

    public LookupRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Crop> crops() {
        return jdbc.query("""
                SELECT crop_code, crop_name, variety
                FROM CROPS
                ORDER BY crop_name, variety, crop_code
                """, CROP);
    }

    public Optional<Crop> crop(String code) {
        return jdbc.query("""
                SELECT crop_code, crop_name, variety
                FROM CROPS
                WHERE crop_code = ?
                """, CROP, code).stream().findFirst();
    }

    public List<Method> methods() {
        return jdbc.query("""
                SELECT met_code, method, met_desc, met_guide
                FROM METHODS
                ORDER BY method
                """, METHOD);
    }

    public Optional<Method> method(String code) {
        return jdbc.query("""
                SELECT met_code, method, met_desc, met_guide
                FROM METHODS
                WHERE met_code = ?
                """, METHOD, code).stream().findFirst();
    }

    public List<PlotType> plotTypes() {
        return jdbc.query("""
                SELECT type_code, plot_type, plot_desc
                FROM TYPES_LOOKUP
                ORDER BY plot_type
                """, PLOT_TYPE);
    }

    public List<Detail> textures() {
        return jdbc.query("""
                SELECT tex_code, soil_tex, tex_desc, tex_guide
                FROM TEXTURES
                ORDER BY soil_tex
                """, (rs, i) -> new Detail(rs.getString("tex_code"), rs.getString("soil_tex"),
                        rs.getString("tex_desc"), rs.getString("tex_guide")));
    }

    public List<Detail> materials() {
        return jdbc.query("""
                SELECT mat_code, bed_mat, mat_desc, mat_guide
                FROM MATERIALS
                ORDER BY bed_mat
                """, (rs, i) -> new Detail(rs.getString("mat_code"), rs.getString("bed_mat"),
                        rs.getString("mat_desc"), rs.getString("mat_guide")));
    }
}
