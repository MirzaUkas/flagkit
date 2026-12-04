create table users (
    id varchar(36) primary key,
    email varchar(255) not null unique,
    password_hash varchar(255) not null
);

create table organisations (
    id varchar(36) primary key,
    name varchar(255) not null
);

create table memberships (
    id varchar(80) primary key,
    user_id varchar(36) not null,
    organisation_id varchar(36) not null,
    role varchar(16) not null,
    unique (user_id, organisation_id)
);

create table projects (
    id varchar(36) primary key,
    organisation_id varchar(36) not null,
    name varchar(255) not null
);

create table project_permissions (
    id varchar(80) primary key,
    user_id varchar(36) not null,
    project_id varchar(36) not null,
    unique (user_id, project_id)
);

create table environments (
    id varchar(36) primary key,
    project_id varchar(36) not null,
    name varchar(255) not null,
    api_key varchar(64) not null unique
);

create table features (
    id varchar(36) primary key,
    project_id varchar(36) not null,
    name varchar(255) not null,
    value_type varchar(16) not null,
    unique (project_id, name)
);

create table feature_options (
    id varchar(36) primary key,
    feature_id varchar(36) not null,
    option_value varchar(1024) not null,
    percentage int not null
);

create table feature_states (
    id varchar(36) primary key,
    feature_id varchar(36) not null,
    environment_id varchar(36) not null,
    scope varchar(16) not null,
    segment_id varchar(36),
    identity_id varchar(36),
    enabled boolean not null,
    state_value varchar(4000) not null,
    priority int not null
);

create table segments (
    id varchar(36) primary key,
    project_id varchar(36) not null,
    name varchar(255) not null
);

create table segment_conditions (
    id varchar(36) primary key,
    segment_id varchar(36) not null,
    trait_key varchar(255) not null,
    operator varchar(16) not null,
    trait_value varchar(1024) not null
);

create table identities (
    id varchar(36) primary key,
    environment_id varchar(36) not null,
    identifier varchar(255) not null,
    unique (environment_id, identifier)
);

create table traits (
    id varchar(128) primary key,
    identity_id varchar(36) not null,
    trait_key varchar(255) not null,
    trait_value varchar(1024) not null,
    unique (identity_id, trait_key)
);

create table webhooks (
    id varchar(36) primary key,
    environment_id varchar(36) not null,
    url varchar(2048) not null
);

create table outbox (
    id varchar(36) primary key,
    environment_id varchar(36) not null,
    payload varchar(4000) not null,
    status varchar(16) not null,
    attempts int not null
);

create table webhook_attempts (
    id varchar(36) primary key,
    webhook_id varchar(36) not null,
    outbox_id varchar(36) not null,
    status varchar(16) not null,
    http_status int
);

create table analytics_events (
    id varchar(36) primary key,
    environment_id varchar(36) not null,
    payload varchar(4000) not null
);
