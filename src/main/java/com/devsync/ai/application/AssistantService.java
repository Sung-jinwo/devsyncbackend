package com.devsync.ai.application;
import java.time.LocalDate; import java.time.ZoneOffset; import java.util.ArrayList; import java.util.List; import java.util.UUID;
import org.springframework.http.HttpStatus; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import com.devsync.ai.domain.AiAssistant;
import com.devsync.ai.domain.AiAssistant.ContextItem;
import com.devsync.daily.domain.DailyContextDirectory;
import com.devsync.decision.domain.DecisionContextDirectory;
import com.devsync.project.application.ProjectAccessPolicy;
import com.devsync.shared.exception.ApiException;
import com.devsync.task.domain.TaskContextDirectory;
import com.devsync.shared.exception.ErrorCode;
@Service
public class AssistantService{
 private final ProjectAccessPolicy access;private final DecisionContextDirectory decisions;private final TaskContextDirectory tasks;private final DailyContextDirectory dailies;private final AiAssistant assistant;
 AssistantService(ProjectAccessPolicy a,DecisionContextDirectory d,TaskContextDirectory t,DailyContextDirectory daily,AiAssistant ai){access=a;decisions=d;tasks=t;dailies=daily;assistant=ai;}
 @Transactional(readOnly=true) public AnswerView answer(UUID actor,UUID project,String question){access.requireMember(project,actor);List<ContextItem> context=context(project,null,null);AiAssistant.AssistantAnswer answer=assistant.answerQuestion(question,context);return new AnswerView(answer.answer(),answer.sources().stream().map(SourceView::from).toList());}
 @Transactional(readOnly=true) public ReboardingView reboarding(UUID actor,UUID project,LocalDate from,LocalDate to){access.requireMember(project,actor);if(to.isBefore(from))throw new ApiException(ErrorCode.INVALID_DATE_RANGE);List<ContextItem> items=context(project,from,to);String summary=items.isEmpty()?"No hay actividad contextual en el intervalo solicitado.":items.stream().map(ContextItem::content).reduce((a,b)->a+" | "+b).orElseThrow();return new ReboardingView(from,to,summary,items.stream().map(SourceView::from).toList());}
 private List<ContextItem> context(UUID project,LocalDate from,LocalDate to){
  var start=from==null?null:from.atStartOfDay().toInstant(ZoneOffset.UTC);var end=to==null?null:to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);List<ContextItem> items=new ArrayList<>();
  decisions.decisions(project).stream().filter(d->within(d.createdAt(),start,end)).map(d->new ContextItem("TECHNICAL_DECISION",d.id(),"Decisión "+d.title()+": "+d.decision()+". "+d.justification())).forEach(items::add);
  tasks.tasks(project).stream().filter(t->within(t.updatedAt(),start,end)).map(t->new ContextItem("TASK",t.id(),"Tarea "+t.title()+" ["+t.status()+"]: "+t.description())).forEach(items::add);
  dailies.updates(project).stream().filter(d->within(d.createdAt(),start,end)).map(d->new ContextItem("DAILY_UPDATE",d.id(),"Daily "+d.date()+": "+d.completedWork()+"; siguiente: "+d.plannedWork()+optional("; bloqueo: ",d.blockers())+optional("; apoyo: ",d.supportNeeded()))).forEach(items::add);
  return List.copyOf(items);
 }
 private boolean within(java.time.Instant value,java.time.Instant start,java.time.Instant end){return start==null||(!value.isBefore(start)&&value.isBefore(end));}
 private String optional(String prefix,String value){return value==null||value.isBlank()?"":prefix+value;}
 public record SourceView(String type,UUID id){static SourceView from(ContextItem i){return new SourceView(i.type(),i.id());}}
 public record AnswerView(String answer,List<SourceView> sources){} public record ReboardingView(LocalDate from,LocalDate to,String summary,List<SourceView> sources){}
}
