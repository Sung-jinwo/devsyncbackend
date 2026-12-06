package com.devsync.decision.domain;
import java.time.Instant; import java.util.UUID;
import jakarta.persistence.Column; import jakarta.persistence.Entity; import jakarta.persistence.Id; import jakarta.persistence.Table;
@Entity @Table(name="technical_decisions")
public class TechnicalDecisionEntity {
 @Id private UUID id; @Column(name="project_id",nullable=false) private UUID projectId;
 @Column(nullable=false,length=200) private String title; @Column(nullable=false,columnDefinition="text") private String context;
 @Column(nullable=false,columnDefinition="text") private String alternatives; @Column(nullable=false,columnDefinition="text") private String decision;
 @Column(nullable=false,columnDefinition="text") private String justification; @Column(name="created_by",nullable=false) private UUID createdBy;
 @Column(name="created_at",nullable=false) private Instant createdAt; @Column(name="updated_at",nullable=false) private Instant updatedAt;
 protected TechnicalDecisionEntity(){}
 public TechnicalDecisionEntity(UUID p,UUID u,String t,String c,String a,String d,String j){id=UUID.randomUUID();projectId=p;createdBy=u;title=t.strip();context=c.strip();alternatives=a.strip();decision=d.strip();justification=j.strip();createdAt=Instant.now();updatedAt=createdAt;}
 public UUID id(){return id;} public UUID projectId(){return projectId;} public UUID createdBy(){return createdBy;} public String title(){return title;} public String context(){return context;} public String alternatives(){return alternatives;} public String decision(){return decision;} public String justification(){return justification;} public Instant createdAt(){return createdAt;}
}
