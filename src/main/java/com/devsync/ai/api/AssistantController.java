package com.devsync.ai.api;
import java.time.LocalDate; import java.util.UUID;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.devsync.ai.application.AssistantService;
import com.devsync.shared.security.CurrentUser;
@RestController @RequestMapping("/api/v1/projects/{projectId}/assistant")
class AssistantController{
 private final AssistantService service;private final CurrentUser current;AssistantController(AssistantService s,CurrentUser c){service=s;current=c;}
 @PostMapping("/questions") AssistantService.AnswerView question(Authentication a,@PathVariable UUID projectId,@Valid @RequestBody QuestionRequest r){return service.answer(current.id(a),projectId,r.question());}
 @GetMapping("/reboarding-summaries") AssistantService.ReboardingView reboarding(Authentication a,@PathVariable UUID projectId,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate from,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate to){return service.reboarding(current.id(a),projectId,from,to);}
 record QuestionRequest(@NotBlank @Size(max=2000) String question){}
}
