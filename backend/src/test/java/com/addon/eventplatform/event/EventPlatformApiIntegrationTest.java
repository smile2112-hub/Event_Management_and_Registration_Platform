package com.addon.eventplatform.event;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;
import javax.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.http.MediaType;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:event-platform-api-test;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=validate"
})
@AutoConfigureMockMvc
class EventPlatformApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void organizationOwnershipAndPublicRegistrationCapacityAreEnforced() throws Exception {
        AuthenticatedClient owner = createOrganization("Organizer");
        AuthenticatedClient otherOrganization = createOrganization("Other Organizer");
        String slug = "capacity-check-" + UUID.randomUUID().toString().substring(0, 8);

        MvcResult createdEvent = mockMvc.perform(owner.request(post("/api/events"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(eventPayload(slug)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode event = objectMapper.readTree(createdEvent.getResponse().getContentAsString(StandardCharsets.UTF_8));
        long eventId = event.get("id").asLong();
        long ticketId = event.get("ticketCategories").get(0).get("id").asLong();

        mockMvc.perform(otherOrganization.request(get("/api/events/{id}", eventId)))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/public/events/{slug}", slug))
            .andExpect(status().isOk());

        String registrationPayload = "{\"ticketCategoryId\":" + ticketId
            + ",\"answers\":{\"fullName\":\"=1+1\",\"email\":\"ada@example.test\"}}";
        MvcResult registration = mockMvc.perform(owner.request(post("/api/public/events/{slug}/registrations", slug))
                .contentType(MediaType.APPLICATION_JSON)
                .content(registrationPayload))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode confirmation = objectMapper.readTree(
            registration.getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertTrue(confirmation.hasNonNull("registrationCode"));

        MvcResult csvExport = mockMvc.perform(owner.request(get("/api/events/{id}/registrations.csv", eventId)))
            .andExpect(status().isOk())
            .andReturn();
        assertTrue(csvExport.getResponse().getContentAsString(StandardCharsets.UTF_8).contains("\"'=1+1\""));

        mockMvc.perform(owner.request(post("/api/public/events/{slug}/registrations", slug))
                .contentType(MediaType.APPLICATION_JSON)
                .content(registrationPayload))
            .andExpect(status().isConflict());
    }

    @Test
    void protectedEventApiRequiresAnAuthenticatedOrganization() throws Exception {
        mockMvc.perform(get("/api/events")).andExpect(status().isUnauthorized());
    }

    @Test
    void allowsCredentialedRequestsFromTheConfiguredFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/events")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "GET"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
            .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    void eventCreationRejectsInvalidSlugs() throws Exception {
        AuthenticatedClient owner = createOrganization("Slug Organizer");

        mockMvc.perform(owner.request(post("/api/events"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Annual meeting\",\"slug\":\"Annual Meeting\"}"))
            .andExpect(status().isBadRequest());
    }

    private AuthenticatedClient createOrganization(String name) throws Exception {
        String email = "organizer-" + UUID.randomUUID() + "@example.test";
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
            .andExpect(status().isOk())
            .andReturn();
        Cookie csrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(csrfCookie);
        String csrfToken = csrfResult.getResponse().getContentAsString(StandardCharsets.UTF_8);

        String registration = objectMapper.writeValueAsString(new OrganizationRegistration(name, email));
        mockMvc.perform(withCsrf(post("/api/auth/register"), csrfCookie, csrfToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(registration))
            .andExpect(status().isOk());

        String login = "{\"email\":\"" + email + "\",\"password\":\"test-password-123\"}";
        MvcResult loginResult = mockMvc.perform(withCsrf(post("/api/auth/login"), csrfCookie, csrfToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(login))
            .andExpect(status().isOk())
            .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);
        return new AuthenticatedClient(session, csrfCookie, csrfToken);
    }

    private String eventPayload(String slug) {
        return "{\"name\":\"Capacity test event\",\"slug\":\"" + slug
            + "\",\"published\":true,\"eventDate\":\"" + LocalDate.now().plusDays(2)
            + "\",\"capacity\":1,\"fields\":["
            + "{\"id\":\"fullName\",\"label\":\"Full name\",\"type\":\"short-text\",\"required\":true},"
            + "{\"id\":\"email\",\"label\":\"Email\",\"type\":\"email\",\"required\":true}],"
            + "\"ticketCategories\":[{\"name\":\"General\",\"quantity\":1}]}";
    }

    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request,
                                                    Cookie cookie, String token) {
        return request.cookie(cookie).header("X-XSRF-TOKEN", token);
    }

    private static final class AuthenticatedClient {
        private final MockHttpSession session;
        private final Cookie csrfCookie;
        private final String csrfToken;

        private AuthenticatedClient(MockHttpSession session, Cookie csrfCookie, String csrfToken) {
            this.session = session;
            this.csrfCookie = csrfCookie;
            this.csrfToken = csrfToken;
        }

        private MockHttpServletRequestBuilder request(MockHttpServletRequestBuilder request) {
            return request.session(session).cookie(csrfCookie).header("X-XSRF-TOKEN", csrfToken);
        }
    }

    private static final class OrganizationRegistration {
        public final String name;
        public final String email;
        public final String password = "test-password-123";

        private OrganizationRegistration(String name, String email) {
            this.name = name;
            this.email = email;
        }
    }
}
