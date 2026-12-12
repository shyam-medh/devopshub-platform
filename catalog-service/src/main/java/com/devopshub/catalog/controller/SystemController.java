package com.devopshub.catalog.controller;

import com.devopshub.catalog.dto.SystemRequest;
import com.devopshub.catalog.dto.SystemResponse;
import com.devopshub.catalog.service.SystemService;
import com.devopshub.common.web.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/systems")
@Tag(name = "Systems")
public class SystemController {

    private final SystemService systemService;

    public SystemController(SystemService systemService) {
        this.systemService = systemService;
    }

    @GetMapping
    public PageResponse<SystemResponse> list(@PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return PageResponse.of(systemService.list(pageable), s -> s);
    }

    @GetMapping("/{id}")
    public SystemResponse get(@PathVariable Long id) {
        return systemService.get(id);
    }

    @PostMapping
    public ResponseEntity<SystemResponse> create(@Valid @RequestBody SystemRequest request) {
        SystemResponse created = systemService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    public SystemResponse update(@PathVariable Long id, @Valid @RequestBody SystemRequest request) {
        return systemService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        systemService.delete(id);
    }
}
