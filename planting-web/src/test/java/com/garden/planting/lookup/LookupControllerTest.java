package com.garden.planting.lookup;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LookupControllerTest {

    @Autowired
    MockMvc mvc;

    @Test
    void methodsComeWithSharedDescriptions() throws Exception {
        mvc.perform(get("/api/lookups/methods"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].label").value("Direct"))
                .andExpect(jsonPath("$[0].description").isNotEmpty())
                .andExpect(jsonPath("$[1].label").value("Transplant"));
    }

    @Test
    void cropsWithTheSameNameStaySeparateByCode() throws Exception {
        mvc.perform(get("/api/lookups/crops"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[?(@.name == 'Tomato')].code",
                        containsInAnyOrder("C001", "C004")));
    }

    @Test
    void plotTypesAreListed() throws Exception {
        mvc.perform(get("/api/lookups/plot-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].label").value("Ground"))
                .andExpect(jsonPath("$[1].label").value("Raised"));
    }

    @Test
    void soilTexturesAndBedMaterialsAreListed() throws Exception {
        mvc.perform(get("/api/lookups/textures"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].label", containsInAnyOrder("Sandy", "Loamy", "Clayey")))
                .andExpect(jsonPath("$[0].guide").isNotEmpty());
        mvc.perform(get("/api/lookups/materials"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", containsInAnyOrder("WOD", "CON", "MET")));
    }
}
