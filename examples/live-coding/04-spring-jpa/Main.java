package study;

import jakarta.persistence.*;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.jpa.repository.JpaRepository;

@SpringBootApplication
public class Main {
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(Main.class);
        app.setDefaultProperties(Map.of(
            "spring.main.web-application-type", "none",
            "spring.datasource.url", "jdbc:h2:mem:live",
            "spring.datasource.username", "sa",
            "spring.datasource.password", "",
            "spring.jpa.hibernate.ddl-auto", "create-drop"));
        app.run(args);
    }
    @Bean
    CommandLineRunner demo(StudentRepository repo) {
        return args -> {
            Student student = repo.save(new Student("Анна"));
            student.setName("Анна Иванова");
            repo.save(student);
            System.out.println(repo.findByNameContainingIgnoreCase("анна"));
            repo.deleteById(student.getId());
            System.out.println("Осталось: " + repo.count());
        };
    }
}

@Entity
@Table(name = "students")
class Student {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String name;
    protected Student() {}
    public Student(String name) { setName(name); }
    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) {
        if (name == null || name.isBlank())
            throw new IllegalArgumentException("Имя обязательно");
        this.name = name.trim();
    }
    public String toString() { return id + ": " + name; }
}

interface StudentRepository extends JpaRepository<Student, Long> {
    List<Student> findByNameContainingIgnoreCase(String name);
}
