package io.github.xoage.library.model;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    private String username;

    @Column(name = "password_hash")
    private String passwordHash;

    /// Хранится строкой ("USER"/"ADMIN"), а не номером.
    @Enumerated(EnumType.STRING)
    private Role role;

    /// Для Hibernate.
    protected AppUser() {
    }

    public AppUser(Integer id, String username, String passwordHash, Role role) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public Integer id() {
        return id;
    }

    public String username() {
        return username;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public Role role() {
        return role;
    }

    /// Пароль и хеш в toString не попадают, чтобы не оказаться в логах.
    @Override
    public String toString() {
        return "AppUser[id=" + id + ", username=" + username + ", role=" + role + "]";
    }
}