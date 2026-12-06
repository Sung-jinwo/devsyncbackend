package com.devsync.task.api;
import java.util.UUID;
import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*;
import com.devsync.shared.security.CurrentUser;
import com.devsync.task.application.TaskService;
@RestController @RequestMapping("/api/v1/projects/{projectId}/indicators")
class IndicatorController{
 private final TaskService tasks;private final CurrentUser current;IndicatorController(TaskService t,CurrentUser c){tasks=t;current=c;}
 @GetMapping TaskService.IndicatorView indicators(Authentication a,@PathVariable UUID projectId){return tasks.indicators(current.id(a),projectId);}
}
