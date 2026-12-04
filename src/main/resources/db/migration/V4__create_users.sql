-- Пользователи и роли для Spring Security.
create table users (
    id integer generated always as identity primary key,
    username varchar(50) not null unique check (length(trim(username)) > 0),
    password_hash varchar(100) not null,
    role varchar(10) not null check (role in ('USER', 'ADMIN'))
);