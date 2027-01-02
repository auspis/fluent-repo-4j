package ch.lazymaple.f4j.repo.testsupport.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Example entity for testing repository operations.
 * Uses Jakarta Persistence annotations for mapping.
 */
@Table(name = "users")
public class User {

    @Id
    private Long id;

    private String name;

    private String email;

    private Integer age;

    private Boolean active;

    private LocalDate birthdate;

    @Column(name = "createdAt")
    private LocalDateTime createdAt;

    @Column(name = "address")
    private String placeOfResidence;

    private String preferences;

    private User() {}

    public User(
            Long id,
            String name,
            String email,
            Integer age,
            Boolean active,
            LocalDate birthdate,
            LocalDateTime createdAt,
            String placeOfResidence,
            String preferences) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.age = age;
        this.active = active;
        this.birthdate = birthdate;
        this.createdAt = createdAt;
        this.placeOfResidence = placeOfResidence;
        this.preferences = preferences;
    }

    public User(String name, String email) {
        this.name = name;
        this.email = email;
    }

    public User(String name, String email, Integer age) {
        this.name = name;
        this.email = email;
        this.age = age;
        active = true;
        createdAt = LocalDateTime.now();
        birthdate = LocalDate.now().minusYears(age);
        placeOfResidence = "Unknown";
        preferences = "{}";
    }

    public User withId(long id) {
        return new User(
                id,
                this.name,
                this.email,
                this.age,
                this.active,
                this.birthdate,
                this.createdAt,
                this.placeOfResidence,
                this.preferences);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Integer getAge() {
        return age;
    }

    public void setAge(Integer age) {
        this.age = age;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
    }

    public LocalDate getBirthdate() {
        return birthdate;
    }

    public void setBirthdate(LocalDate birthdate) {
        this.birthdate = birthdate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getPlaceOfResidence() {
        return placeOfResidence;
    }

    public void setPlaceOfResidence(String placeOfResidence) {
        this.placeOfResidence = placeOfResidence;
    }

    public String getPreferences() {
        return preferences;
    }

    public void setPreferences(String preferences) {
        this.preferences = preferences;
    }
}
