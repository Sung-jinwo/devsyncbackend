package com.devsync.decision.api;
import java.util.List; import java.util.UUID;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.devsync.decision.application.DecisionService;
import com.devsync.shared.security.CurrentUser;
@RestController @RequestMapping("/api/v1/projects/{projectId}/decisions")
class DecisionController{
 private final DecisionService service;private final CurrentUser current;
 DecisionController(DecisionService s,CurrentUser c){service=s;current=c;}
 @PostMapping @ResponseStatus(HttpStatus.CREATED) DecisionService.DecisionView create(Authentication a,@PathVariable UUID projectId,@Valid @RequestBody Request r){return service.create(current.id(a),projectId,r.command());}
 @GetMapping List<DecisionService.DecisionView> list(Authentication a,@PathVariable UUID projectId){return service.list(current.id(a),projectId);}
 @GetMapping("/{id}") DecisionService.DecisionView get(Authentication a,@PathVariable UUID projectId,@PathVariable UUID id){return service.get(current.id(a),projectId,id);}
 record Request(@NotBlank @Size(max=200) String title,@NotBlank @Size(max=10000) String context,@NotBlank @Size(max=10000) String alternatives,@NotBlank @Size(max=10000) String decision,@NotBlank @Size(max=10000) String justification){DecisionService.DecisionCommand command(){return new DecisionService.DecisionCommand(title,context,alternatives,decision,justification);}}
}
