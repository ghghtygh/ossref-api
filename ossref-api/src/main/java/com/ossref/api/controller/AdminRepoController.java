package com.ossref.api.controller;

import com.ossref.api.dto.SubmitRepoRequest;
import com.ossref.api.dto.SubmitRepoResponse;
import com.ossref.api.dto.UpdateRepoRequest;
import com.ossref.core.application.repo.SubmitRepoService;
import com.ossref.core.domain.repo.Repo;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/repos")
@RequiredArgsConstructor
public class AdminRepoController {

    private final SubmitRepoService submitRepoService;

    @PostMapping
    public ResponseEntity<SubmitRepoResponse> submit(@Valid @RequestBody SubmitRepoRequest request) {
        Repo saved = submitRepoService.submit(request.toCommand());
        return ResponseEntity.status(HttpStatus.CREATED).body(SubmitRepoResponse.from(saved));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<SubmitRepoResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRepoRequest request) {
        Repo updated = submitRepoService.update(id, request.toCommand());
        return ResponseEntity.ok(SubmitRepoResponse.from(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        submitRepoService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
