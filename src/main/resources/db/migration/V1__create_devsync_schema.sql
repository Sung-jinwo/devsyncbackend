create table users (
    id uuid primary key,
    email varchar(320) not null,
    password_hash varchar(255) not null,
    display_name varchar(120) not null,
    role varchar(24) not null,
    active boolean not null default true,
    version bigint not null default 0,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null,
    constraint uk_users_email unique (email),
    constraint ck_users_role check (role in ('ADMIN', 'LEAD', 'DEVELOPER'))
);

create table projects (
    id uuid primary key,
    name varchar(160) not null,
    description text,
    archived boolean not null default false,
    created_by uuid not null references users(id),
    version bigint not null default 0,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null
);

create table project_members (
    id uuid primary key,
    project_id uuid not null references projects(id) on delete cascade,
    user_id uuid not null references users(id),
    membership_role varchar(24) not null,
    joined_at timestamp with time zone not null,
    constraint uk_project_members_project_user unique (project_id, user_id),
    constraint ck_project_members_role check (membership_role in ('LEAD', 'MEMBER'))
);

create table tasks (
    id uuid primary key,
    project_id uuid not null references projects(id) on delete cascade,
    title varchar(200) not null,
    description text not null,
    task_type varchar(24) not null,
    acceptance_criteria text not null,
    priority varchar(16) not null,
    status varchar(24) not null,
    assignee_id uuid references users(id),
    due_date date,
    repository_url varchar(500),
    pull_request_url varchar(500),
    created_by uuid not null references users(id),
    version bigint not null default 0,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null,
    constraint ck_tasks_type check (task_type in ('FEATURE', 'BUG', 'REFACTOR', 'TESTING', 'DOCUMENTATION')),
    constraint ck_tasks_priority check (priority in ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
    constraint ck_tasks_status check (status in ('PENDING', 'IN_PROGRESS', 'IN_REVIEW', 'COMPLETED', 'BLOCKED'))
);

create table task_dependencies (
    id uuid primary key,
    task_id uuid not null references tasks(id) on delete cascade,
    depends_on_task_id uuid not null references tasks(id) on delete cascade,
    created_at timestamp with time zone not null,
    constraint uk_task_dependencies_pair unique (task_id, depends_on_task_id),
    constraint ck_task_dependencies_not_self check (task_id <> depends_on_task_id)
);

create table task_blockers (
    id uuid primary key,
    task_id uuid not null references tasks(id) on delete cascade,
    reason text not null,
    support_user_id uuid references users(id),
    blocked_by uuid not null references users(id),
    blocked_at timestamp with time zone not null,
    resolution text,
    resolved_by uuid references users(id),
    resolved_at timestamp with time zone
);

create table task_activities (
    id uuid primary key,
    task_id uuid not null references tasks(id) on delete cascade,
    actor_id uuid not null references users(id),
    activity_type varchar(32) not null,
    details text,
    created_at timestamp with time zone not null
);

create table daily_updates (
    id uuid primary key,
    project_id uuid not null references projects(id) on delete cascade,
    user_id uuid not null references users(id),
    update_date date not null,
    completed_work text not null,
    planned_work text not null,
    blockers text,
    support_needed text,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null,
    constraint uk_daily_project_user_date unique (project_id, user_id, update_date)
);

create table technical_decisions (
    id uuid primary key,
    project_id uuid not null references projects(id) on delete cascade,
    title varchar(200) not null,
    context text not null,
    alternatives text not null,
    decision text not null,
    justification text not null,
    created_by uuid not null references users(id),
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null
);

create table duplicate_reviews (
    id uuid primary key,
    project_id uuid not null references projects(id) on delete cascade,
    requested_by uuid not null references users(id),
    candidate_payload text not null,
    confirmation_token varchar(128) not null,
    expires_at timestamp with time zone not null,
    confirmed_at timestamp with time zone,
    cancelled_at timestamp with time zone,
    created_task_id uuid references tasks(id),
    created_at timestamp with time zone not null,
    constraint uk_duplicate_reviews_token unique (confirmation_token)
);

create table ai_interactions (
    id uuid primary key,
    project_id uuid not null references projects(id) on delete cascade,
    user_id uuid not null references users(id),
    interaction_type varchar(32) not null,
    prompt_text text,
    response_text text not null,
    source_references text,
    created_at timestamp with time zone not null
);

create index idx_project_members_user on project_members(user_id);
create index idx_tasks_project_status on tasks(project_id, status);
create index idx_tasks_assignee on tasks(assignee_id);
create index idx_task_dependencies_dependency on task_dependencies(depends_on_task_id);
create index idx_task_blockers_task_resolved on task_blockers(task_id, resolved_at);
create index idx_task_activities_task_created on task_activities(task_id, created_at);
create index idx_daily_updates_project_date on daily_updates(project_id, update_date);
create index idx_decisions_project_created on technical_decisions(project_id, created_at);
create index idx_ai_interactions_project_created on ai_interactions(project_id, created_at);
