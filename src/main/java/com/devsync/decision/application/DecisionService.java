package com.devsync.decision.application;
import java.time.Instant; import java.util.List; import java.util.UUID;
import org.springframework.http.HttpStatus; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
import com.devsync.decision.domain.DecisionContextDirectory;
import com.devsync.decision.domain.TechnicalDecisionEntity;
import com.devsync.decision.persistence.TechnicalDecisionRepository;
import com.devsync.project.application.ProjectAccessPolicy;
import com.devsync.shared.exception.ApiException;
import com.devsync.shared.exception.ErrorCode;
@Service
public class DecisionService implements DecisionContextDirectory{
 private final TechnicalDecisionRepository repo; private final ProjectAccessPolicy access;
 DecisionService(TechnicalDecisionRepository r,ProjectAccessPolicy a){repo=r;access=a;}
 @Transactional public DecisionView create(UUID actor,UUID project,DecisionCommand c){access.requireMember(project,actor);return view(repo.save(new TechnicalDecisionEntity(project,actor,c.title(),c.context(),c.alternatives(),c.decision(),c.justification())));}
 @Transactional(readOnly=true) public List<DecisionView> list(UUID actor,UUID project){access.requireMember(project,actor);return repo.findAllByProjectIdOrderByCreatedAtDesc(project).stream().map(this::view).toList();}
 @Transactional(readOnly=true) public DecisionView get(UUID actor,UUID project,UUID id){access.requireMember(project,actor);return view(repo.findByIdAndProjectId(id,project).orElseThrow(()->new ApiException(ErrorCode.DECISION_NOT_FOUND)));}
 @Override @Transactional(readOnly=true) public List<DecisionContext> decisions(UUID project){return repo.findAllByProjectIdOrderByCreatedAtDesc(project).stream().map(d->new DecisionContext(d.id(),d.title(),d.context(),d.decision(),d.justification(),d.createdAt())).toList();}
 private DecisionView view(TechnicalDecisionEntity d){return new DecisionView(d.id(),d.projectId(),d.title(),d.context(),d.alternatives(),d.decision(),d.justification(),d.createdBy(),d.createdAt());}
 public record DecisionCommand(String title,String context,String alternatives,String decision,String justification){}
 public record DecisionView(UUID id,UUID projectId,String title,String context,String alternatives,String decision,String justification,UUID createdBy,Instant createdAt){}
}
