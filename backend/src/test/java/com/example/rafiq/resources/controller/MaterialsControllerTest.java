package com.example.rafiq.resources.controller;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rafiq.resources.api.MaterialItemResponse;
import com.example.rafiq.resources.service.MaterialsService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class MaterialsControllerTest {

    private static final UUID STUDENT = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String URL = "/api/v1/resources/materials";

    private MaterialsService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(MaterialsService.class);
        mockMvc =
                MockMvcBuilders.standaloneSetup(new MaterialsController(service, () -> STUDENT)).build();
    }

    @Test
    void returnsTheMaterialsAsJson() throws Exception {
        when(service.list(STUDENT, null))
                .thenReturn(
                        List.of(
                                new MaterialItemResponse(
                                        "r1", "exam", "Midterm", "Algorithms", "https://example.com/midterm")));

        mockMvc
                .perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].id").value("r1"))
                .andExpect(jsonPath("$.items[0].kind").value("exam"))
                .andExpect(jsonPath("$.items[0].title").value("Midterm"))
                .andExpect(jsonPath("$.items[0].courseName").value("Algorithms"))
                .andExpect(jsonPath("$.items[0].resourceUrl").value("https://example.com/midterm"));
    }

    @Test
    void sendsAPrivateNoStoreCacheHeader() throws Exception {
        when(service.list(STUDENT, null)).thenReturn(List.of());

        String cacheControl =
                mockMvc
                        .perform(get(URL))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getHeader("Cache-Control");

        assertNotNull(cacheControl);
        assertTrue(cacheControl.contains("no-store"));
        assertTrue(cacheControl.contains("private"));
    }

    @Test
    void passesTheSelectedCourseToTheService() throws Exception {
        UUID course = UUID.randomUUID();
        when(service.list(STUDENT, course)).thenReturn(List.of());

        mockMvc
                .perform(get(URL).param("courseId", course.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty());

        verify(service).list(STUDENT, course);
    }

    @Test
    void rejectsACourseIdThatIsNotAUuid() throws Exception {
        mockMvc.perform(get(URL).param("courseId", "not-a-uuid")).andExpect(status().isBadRequest());

        verifyNoInteractions(service);
    }
}