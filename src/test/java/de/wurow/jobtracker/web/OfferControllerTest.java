package de.wurow.jobtracker.web;

import de.wurow.jobtracker.JobOffer;
import de.wurow.jobtracker.JobOfferRepository;
import de.wurow.jobtracker.OfferStatus;
import de.wurow.jobtracker.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithAnonymousUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OfferController.class)
@Import(SecurityConfig.class)
@WithMockUser
class OfferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JobOfferRepository jobOfferRepository;

    private static final String id = "arbeitsagentur:1";

    private final JobOffer offer = new JobOffer(id, "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");


    @Test
    void returnsEmptyListWhenNoOfferExist() throws Exception {
        mockMvc.perform(get("/api/offers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void returnsOfferById() throws Exception {
        JobOffer offer = new JobOffer("arbeitsagentur:1", "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");

        String id = "arbeitsagentur:1";

        when(jobOfferRepository.findById(id)).thenReturn(Optional.of(offer));

        mockMvc.perform(get("/api/offers/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(offer.getId()))
                .andExpect(jsonPath("$.titel").value(offer.getTitel()));
    }

    @Test
    void returns404WhenNotFound() throws Exception {
        String id = "gibt-es-nicht";

        when(jobOfferRepository.findById(id)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/offers/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Angebot gibt-es-nicht nicht gefunden"));
    }

    @Test
    void filtersOffersByStatus() throws Exception {
        JobOffer offer = new JobOffer("arbeitsagentur:1", "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");

        when(jobOfferRepository.findByStatus(OfferStatus.NEU)).thenReturn(List.of(offer));

        mockMvc.perform(get("/api/offers?status=NEU"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("NEU"));
    }

    @Test
    void rejectInvalidStatusParameter() throws Exception {
        mockMvc.perform(get("/api/offers?status=QUATSCH"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void updateStatusWithPatch() throws Exception {

        String id = "arbeitsagentur:1";
        JobOffer offer = new JobOffer(id, "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");

        when(jobOfferRepository.findById(id)).thenReturn(Optional.of(offer));

        when(jobOfferRepository.save(any())).thenReturn(offer);

        mockMvc.perform(patch("/api/offers/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INTERESSANT\"}")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INTERESSANT"));
    }

    @Test
    void hideInactiveOffers() throws Exception {
        String id = "arbeitsagentur:1";
        JobOffer offer = new JobOffer(id, "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");
        offer.changeActive(false);

        when(jobOfferRepository.findAll()).thenReturn(List.of(offer));

        mockMvc.perform(get("/api/offers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/offers?all=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void showInactiveOfferWithStatus() throws Exception {
        String id = "arbeitsagentur:1";
        JobOffer offer = new JobOffer(id, "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");
        offer.changeActive(false);
        offer.changeStatus(OfferStatus.BEWORBEN);

        when(jobOfferRepository.findAll()).thenReturn(List.of(offer));

        mockMvc.perform(get("/api/offers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void deleteInactiveOffer() throws Exception {
        String id = "arbeitsagentur:1";
        JobOffer offer = new JobOffer(id, "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");
        offer.changeActive(false);

        when(jobOfferRepository.findById(id)).thenReturn(Optional.of(offer));

        mockMvc.perform(delete("/api/offers/" + id)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(jobOfferRepository).delete(offer);
    }

    @Test
    void rejectsDeletingActiveOffer() throws Exception {
        String id = "arbeitsagentur:1";
        JobOffer offer = new JobOffer(id, "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");

        when(jobOfferRepository.findById(id)).thenReturn(Optional.of(offer));

        mockMvc.perform(delete("/api/offers/" + id)
                        .with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Aktive Angebote können nicht gelöscht werden"));

        verify(jobOfferRepository, never()).delete(offer);

    }

    @Test
    void returns404WhenDeletingUnknownOffer() throws Exception {
        String id = "gibt-es-nicht";
        when(jobOfferRepository.findById(id)).thenReturn(Optional.empty());

        mockMvc.perform(delete("/api/offers/" + id)
                        .with(csrf()))
                .andExpect(status().isNotFound());

    }

    @Test
    @WithAnonymousUser
    void rejectAnonymousAccess() throws Exception{
        mockMvc.perform(get("/api/offers").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectDeleteWithoutCsrfToken() throws Exception {
        mockMvc.perform(delete("/api/offers/arbeitsagentur:1"))
                .andExpect(status().isForbidden());

        verify(jobOfferRepository, never()).delete(any());
    }

    @Test
    void hidesOffersWithoutInterest() throws Exception {
        String id = "arbeitsagentur:1";
        JobOffer offer = new JobOffer(id, "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");
        offer.changeStatus(OfferStatus.KEIN_INTERESSE);

        when(jobOfferRepository.findAll()).thenReturn(List.of(offer));

        mockMvc.perform(get("/api/offers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/offers?all=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void showsOffersWithoutInterestWhenFiltered() throws Exception {
        String id = "arbeitsagentur:1";
        JobOffer offer = new JobOffer(id, "Testtitel", "Testfirma", "Testort", "https://google.com", LocalDate.of(2026, 1, 1), "Testquelle");
        offer.changeStatus(OfferStatus.KEIN_INTERESSE);

        when(jobOfferRepository.findByStatus(OfferStatus.KEIN_INTERESSE)).thenReturn(List.of(offer));

        mockMvc.perform(get("/api/offers?status=KEIN_INTERESSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void savesNoteWithStatus() throws Exception{
        when(jobOfferRepository.findById(id)).thenReturn(Optional.of(offer));
        when(jobOfferRepository.save(any())).thenReturn(offer);

        mockMvc.perform(patch("/api/offers/" + id)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status":"KEIN_INTERESSE","notiz":"schlecht erreichbar"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notiz").value("schlecht erreichbar"));
    }

    @Test
    void keepsNoteWhenNotSent() throws Exception {
        offer.changeNote("alt");

        when(jobOfferRepository.findById(id)).thenReturn(Optional.of(offer));
        when(jobOfferRepository.save(any())).thenReturn(offer);

        mockMvc.perform(patch("/api/offers/" + id)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"status":"BEWORBEN"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notiz").value("alt"));
    }

    @Test
    void rejectsTooLongNote() throws Exception {
        String body =
                "{\"status\":\"BEWORBEN\",\"notiz\":\"" + "x".repeat(501) + "\"}";

        mockMvc.perform(patch("/api/offers/arbeitsagentur:1")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.notiz").exists());
    }
}