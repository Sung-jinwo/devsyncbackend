package com.devsync.daily.api;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devsync.daily.application.DailyService;
import com.devsync.shared.security.CurrentUser;

@RestController
@RequestMapping("/api/v1/projects/{projectId}")
class DailyController {
    private final DailyService service; private final CurrentUser currentUser;
    DailyController(DailyService service, CurrentUser currentUser) { this.service = service; this.currentUser = currentUser; }

    @PostMapping("/daily-updates") @ResponseStatus(HttpStatus.CREATED)
    DailyService.DailyView create(Authentication auth, @PathVariable UUID projectId, @Valid @RequestBody DailyRequest request) {
        return service.create(currentUser.id(auth), projectId, request.command());
    }
    @GetMapping("/daily-updates")
    List<DailyService.DailyView> list(Authentication auth, @PathVariable UUID projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.list(currentUser.id(auth), projectId, date);
    }
    @GetMapping("/daily-summaries")
    DailyService.DailySummary summary(Authentication auth, @PathVariable UUID projectId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.summary(currentUser.id(auth), projectId, date);
    }
    record DailyRequest(@NotNull LocalDate updateDate, @NotBlank @Size(max=10000) String completedWork,
            @NotBlank @Size(max=10000) String plannedWork, @Size(max=10000) String blockers,
            @Size(max=10000) String supportNeeded) {
        DailyService.DailyCommand command() { return new DailyService.DailyCommand(updateDate, completedWork, plannedWork, blockers, supportNeeded); }
    }
}
