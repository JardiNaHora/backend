-- Estrutura que a API criava sozinha até aqui (ddl-auto: update), agora escrita.
-- Banco novo: cria tudo. Banco que já existe: só acrescenta o que faltar; nenhum dado muda.

create table if not exists tb_user_roles (
    role_id bigserial not null,
    role_name varchar(255),
    constraint tb_user_roles_pkey PRIMARY KEY (role_id)
);
create table if not exists tb_user (
    user_id uuid not null,
    account_non_expired boolean,
    account_non_locked boolean,
    confirmation_token varchar(255),
    credentials_non_expired boolean,
    email varchar(255),
    email_confirmed boolean,
    is_enabled boolean,
    password varchar(255),
    provider_id varchar(255),
    registration_source varchar(255),
    token_expiration timestamp(6),
    username varchar(255),
    constraint tb_user_pkey PRIMARY KEY (user_id),
    constraint tb_user_registration_source_check CHECK (((registration_source)::text = ANY ((ARRAY['GITHUB'::character varying, 'GOOGLE'::character varying])::text[])))
);
create table if not exists tb_vehicle (
    id uuid not null,
    name varchar(255),
    passengers integer,
    plate varchar(255),
    type varchar(255),
    constraint tb_vehicle_pkey PRIMARY KEY (id)
);
create table if not exists tb_travel (
    id uuid not null,
    date timestamp(6),
    distance_traveled integer,
    driver varchar(255),
    end_time timestamp(6),
    number_of_trips integer,
    start_time timestamp(6),
    vehicle varchar(255),
    constraint tb_travel_pkey PRIMARY KEY (id)
);
create table if not exists tb_trip (
    id uuid not null,
    arrival_estimate timestamp(6),
    departure_time timestamp(6),
    route varchar(255),
    trip_date timestamp(6),
    trip_number integer,
    constraint tb_trip_pkey PRIMARY KEY (id)
);
create table if not exists tb_report (
    id uuid not null,
    generation_date timestamp(6),
    constraint tb_report_pkey PRIMARY KEY (id)
);
create table if not exists tb_special_occurrence (
    id uuid not null,
    created_at timestamp(6) with time zone,
    destination varchar(255),
    end_date date,
    end_time time(6),
    number_of_trips integer,
    reason varchar(255),
    start_date date,
    start_time time(6),
    type varchar(255),
    constraint tb_special_occurrence_pkey PRIMARY KEY (id),
    constraint tb_special_occurrence_destination_check CHECK (((destination)::text = ANY ((ARRAY['CAMPUS'::character varying, 'METRO'::character varying])::text[]))),
    constraint tb_special_occurrence_type_check CHECK (((type)::text = ANY ((ARRAY['REMOVE'::character varying, 'ADD'::character varying])::text[])))
);
create table if not exists user_role (
    user_id uuid not null,
    role_id bigint not null,
    constraint user_role_pkey PRIMARY KEY (user_id, role_id),
    constraint fk430om9qnxgilp5cvcbeyovi37 FOREIGN KEY (user_id) REFERENCES tb_user(user_id),
    constraint fkbnjenf8syve54w66qc5om2f9t FOREIGN KEY (role_id) REFERENCES tb_user_roles(role_id)
);
create table if not exists tb_device_token (
    device_token_id uuid not null,
    device_id varchar(100),
    device_type varchar(20),
    is_active boolean,
    last_used_date timestamp(6),
    latitude double precision,
    longitude double precision,
    notification_enabled boolean,
    registration_date timestamp(6),
    token varchar(500) not null,
    user_id uuid not null,
    constraint uk_o2tncyo1wm0s35j817hp8xi1j UNIQUE (token),
    constraint tb_device_token_pkey PRIMARY KEY (device_token_id),
    constraint fk1wbcfojddu57d6efavf9r88t6 FOREIGN KEY (user_id) REFERENCES tb_user(user_id)
);
create table if not exists tb_embedded_system (
    id uuid not null,
    accelerometer_sensor double precision,
    data_collection_time timestamp(6) not null,
    gps_position varchar(100),
    gyroscope_sensor double precision,
    system_name varchar(255),
    vehicle_id uuid not null,
    constraint tb_embedded_system_pkey PRIMARY KEY (id),
    constraint fk3wxs6tclo3tv2pmp947uvno2y FOREIGN KEY (vehicle_id) REFERENCES tb_vehicle(id)
);
create table if not exists tb_notification (
    id uuid not null,
    data varchar(1000),
    is_read boolean,
    message varchar(500),
    notification_type varchar(50),
    read_date timestamp(6),
    send_date timestamp(6),
    title varchar(200),
    user_id uuid,
    vehicle_id uuid,
    constraint tb_notification_pkey PRIMARY KEY (id),
    constraint fk9ihj3k9lv33u6qd10wq18f482 FOREIGN KEY (user_id) REFERENCES tb_user(user_id),
    constraint fkbfhhwh8p0q9m6dv5lpbr2oqur FOREIGN KEY (vehicle_id) REFERENCES tb_vehicle(id)
);

-- Banco criado por uma versão mais antiga da API pode ter menos colunas.
alter table tb_user_roles
    add column if not exists role_name varchar(255);
alter table tb_user
    add column if not exists account_non_expired boolean,
    add column if not exists account_non_locked boolean,
    add column if not exists confirmation_token varchar(255),
    add column if not exists credentials_non_expired boolean,
    add column if not exists email varchar(255),
    add column if not exists email_confirmed boolean,
    add column if not exists is_enabled boolean,
    add column if not exists password varchar(255),
    add column if not exists provider_id varchar(255),
    add column if not exists registration_source varchar(255),
    add column if not exists token_expiration timestamp(6),
    add column if not exists username varchar(255);
alter table tb_vehicle
    add column if not exists name varchar(255),
    add column if not exists passengers integer,
    add column if not exists plate varchar(255),
    add column if not exists type varchar(255);
alter table tb_travel
    add column if not exists date timestamp(6),
    add column if not exists distance_traveled integer,
    add column if not exists driver varchar(255),
    add column if not exists end_time timestamp(6),
    add column if not exists number_of_trips integer,
    add column if not exists start_time timestamp(6),
    add column if not exists vehicle varchar(255);
alter table tb_trip
    add column if not exists arrival_estimate timestamp(6),
    add column if not exists departure_time timestamp(6),
    add column if not exists route varchar(255),
    add column if not exists trip_date timestamp(6),
    add column if not exists trip_number integer;
alter table tb_report
    add column if not exists generation_date timestamp(6);
alter table tb_special_occurrence
    add column if not exists created_at timestamp(6) with time zone,
    add column if not exists destination varchar(255),
    add column if not exists end_date date,
    add column if not exists end_time time(6),
    add column if not exists number_of_trips integer,
    add column if not exists reason varchar(255),
    add column if not exists start_date date,
    add column if not exists start_time time(6),
    add column if not exists type varchar(255);
alter table tb_device_token
    add column if not exists device_id varchar(100),
    add column if not exists device_type varchar(20),
    add column if not exists is_active boolean,
    add column if not exists last_used_date timestamp(6),
    add column if not exists latitude double precision,
    add column if not exists longitude double precision,
    add column if not exists notification_enabled boolean,
    add column if not exists registration_date timestamp(6);
alter table tb_embedded_system
    add column if not exists accelerometer_sensor double precision,
    add column if not exists gps_position varchar(100),
    add column if not exists gyroscope_sensor double precision,
    add column if not exists system_name varchar(255);
alter table tb_notification
    add column if not exists data varchar(1000),
    add column if not exists is_read boolean,
    add column if not exists message varchar(500),
    add column if not exists notification_type varchar(50),
    add column if not exists read_date timestamp(6),
    add column if not exists send_date timestamp(6),
    add column if not exists title varchar(200),
    add column if not exists user_id uuid,
    add column if not exists vehicle_id uuid;
