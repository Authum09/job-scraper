package de.wurow.jobtracker.web;

import de.wurow.jobtracker.SearchProfile;
import de.wurow.jobtracker.SearchProfileRepository;
import de.wurow.jobtracker.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(ProfileController.class)
@Import(SecurityConfig.class)
@WithMockUser
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SearchProfileRepository searchProfileRepository;


    private SearchProfile profile() {
        return new SearchProfile("Ausbildung zum Fachinformatiker für Anwendungsentwicklung",
                "Herne",
                20,
                4,
                List.of("anwendungsentwicklung"),
                List.of("studium"));
    }

    private SearchProfile profileWithId(long id) {
        SearchProfile profile = profile();
        ReflectionTestUtils.setField(profile, "id", id);
        return profile;
    }

    private String validBody() {
        return """
                {
                  "berufsbezeichnung": "Anwendungsentwickler",
                  "ort": "Dortmund",
                  "umkreis": 30,
                  "angebotsart": 4,
                  "pflicht": ["entwicklung"],
                  "ausschluss": ["studium"]
                }
                """;
    }

    @Test
    void returnsAllProfiles() throws Exception {

        when(searchProfileRepository.findAll()).thenReturn(List.of(profile()));

        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void returnsProfileById() throws Exception {
        Long id = 1L;
        when(searchProfileRepository.findById(id)).thenReturn(Optional.of(profileWithId(id)));

        mockMvc.perform(get("/api/profiles/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.ort").value("Herne"));
    }

    @Test
    void returns404WhenProfileNotFound() throws Exception {
        when(searchProfileRepository.findById(1L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/profiles/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Profil 1 nicht gefunden"));
    }

    @Test
    void createsProfile() throws Exception {

        when(searchProfileRepository.save(any())).thenReturn(profileWithId(1L));

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody())
                        .with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1L));

        verify(searchProfileRepository).save(any());
    }

    @Test
    void rejectsEmptyLocation() throws Exception {

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody().replace("Dortmund", ""))
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.ort").exists());
    }

    @Test
    void rejectsNegativeRadius() throws Exception {
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody().replace("\"umkreis\": 30", "\"umkreis\": -5"))
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.umkreis").exists());
    }

    @Test
    void rejectsMissingLists() throws Exception {
        String body = """
                {
                  "berufsbezeichnung": "Anwendungsentwickler",
                  "ort": "Dortmund",
                  "umkreis": 30,
                  "angebotsart": 4
                }
                """;

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.pflicht").exists())
                .andExpect(jsonPath("$.fieldErrors.ausschluss").exists());
    }

    @Test
    void reportsAllErrorsAtOnce() throws Exception {
        String body = validBody()
                .replace("Dortmund", "")
                .replace("\"umkreis\": 30", "\"umkreis\": -5");

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.ort").exists())
                .andExpect(jsonPath("$.fieldErrors.umkreis").exists());
    }

    @Test
    void updateProfile() throws Exception {
        SearchProfile existing = profileWithId(1L);

        when(searchProfileRepository.findById(1L)).thenReturn(Optional.of(existing));
        when(searchProfileRepository.save(any())).thenReturn(existing);

        mockMvc.perform(put("/api/profiles/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody())
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ort").value("Dortmund"));
    }

    @Test
    void returns404WhenUpdatingUnknownProfile() throws Exception {
        Long id = 1L;

        when(searchProfileRepository.findById(id)).thenReturn(Optional.empty());

        mockMvc.perform(put("/api/profiles/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody())
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Profil " + id + " nicht gefunden"));

        verify(searchProfileRepository, never()).save(any());
    }

    @Test
    void deletesProfile() throws Exception {
        Long id = 1L;

        when(searchProfileRepository.existsById(id)).thenReturn(true);

        mockMvc.perform(delete("/api/profiles/" + id)
                        .with(csrf()))
                .andExpect(status().isNoContent());

        verify(searchProfileRepository).deleteById(id);
    }

    @Test
    void returns404WhenDeletingUnknownProfile() throws Exception {
        Long id = 1L;

        when(searchProfileRepository.existsById(id)).thenReturn(false);

        mockMvc.perform(delete("/api/profiles/" + id)
                        .with(csrf()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Profil " + id + " nicht gefunden"));


        verify(searchProfileRepository, never()).deleteById(id);
    }

}