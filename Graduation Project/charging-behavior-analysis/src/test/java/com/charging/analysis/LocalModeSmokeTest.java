package com.charging.analysis;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local")
class LocalModeSmokeTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void rootAndStaticRoutesShouldForwardToSpaEntry() throws Exception {
        mockMvc.perform(get("/"))
            .andExpect(status().isOk())
            .andExpect(view().name("forward:/index.html"));

        mockMvc.perform(get("/dashboard"))
            .andExpect(status().isOk())
            .andExpect(view().name("forward:/index.html"));

        mockMvc.perform(get("/login"))
            .andExpect(status().isOk())
            .andExpect(view().name("forward:/login.html"));

        mockMvc.perform(get("/login.html"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/js/login.js"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/js/app.js"))
            .andExpect(status().isOk());

        mockMvc.perform(get("/css/app.css"))
            .andExpect(status().isOk());
    }
}
