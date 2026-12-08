package de.wurow.jobtracker.web;

import de.wurow.jobtracker.ScrapingService;
import de.wurow.jobtracker.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(ScrapingController.class)
@Import(SecurityConfig.class)
@WithMockUser
class ScrapingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ScrapingService scrapingService;

    @Test
    void triggersScraping() throws Exception {
        when(scrapingService.run()).thenReturn(true);

        mockMvc.perform(post("/api/scraping/run")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(scrapingService).run();
    }

    @Test
    void reportsFailedScraping() throws Exception {
        when(scrapingService.run()).thenReturn(false);

        mockMvc.perform(post("/api/scraping/run")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false));

        verify(scrapingService).run();
    }

}