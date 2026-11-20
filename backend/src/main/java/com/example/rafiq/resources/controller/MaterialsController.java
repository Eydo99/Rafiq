package com.example.rafiq.resources.controller;

import com.example.rafiq.resources.api.MaterialsResponse;
import com.example.rafiq.resources.service.CurrentStudentProvider;
import com.example.rafiq.resources.service.MaterialsService;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/resources")
public class MaterialsController {

    private final MaterialsService service;
    private final CurrentStudentProvider currentStudent;

    public MaterialsController(MaterialsService service, CurrentStudentProvider currentStudent) {
        this.service = service;
        this.currentStudent = currentStudent;
    }

    @GetMapping("/materials")
    public ResponseEntity<MaterialsResponse> materials(
            @RequestParam(required = false) UUID courseId) {
        var items = service.list(currentStudent.currentStudentId(), courseId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(new MaterialsResponse(items));
    }
}