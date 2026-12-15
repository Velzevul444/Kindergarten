package livecoding;

import jakarta.persistence.*;
import java.util.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@SpringBootApplication
public class Main {
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(Main.class);
        app.setDefaultProperties(Map.of(
            "spring.main.web-application-type", "none",
            "spring.datasource.url", "jdbc:postgresql://localhost:5432/live_coding",
            "spring.datasource.username", "postgres",
            "spring.datasource.password", "YOUR_PASSWORD",
            "spring.jpa.hibernate.ddl-auto", "update",
            "spring.jpa.show-sql", "true"
        ));

        try (var context = app.run(args);
             Scanner scanner = new Scanner(System.in)) {
            var repository = context.getBean(UserRepository.class);
            while (true) {
                System.out.println("""
                    1 — Добавить пользователя
                    2 — Показать всех
                    3 — Найти по ID
                    4 — Найти по имени
                    5 — Изменить имя
                    6 — Удалить
                    0 — Выход
                    """);
                if (!scanner.hasNextLine()) return;
                String command = scanner.nextLine().trim();
                try {
                    switch (command) {
                        case "1" -> {
                            System.out.print("Имя: ");
                            User user = new User(scanner.nextLine());
                            System.out.println("Добавлен: " + repository.save(user));
                        }
                        case "2" -> repository.findAll().forEach(System.out::println);
                        case "3" -> {
                            var user = repository.findById(readId(scanner));
                            System.out.println(user.map(User::toString).orElse("Не найден"));
                        }
                        case "4" -> {
                            System.out.print("Имя для поиска: ");
                            repository.findByName(scanner.nextLine().trim())
                                .forEach(System.out::println);
                        }
                        case "5" -> {
                            User user = repository.findById(readId(scanner))
                                .orElseThrow(() -> new IllegalArgumentException("Не найден"));
                            System.out.print("Новое имя: ");
                            user.setName(scanner.nextLine());
                            System.out.println("Изменён: " + repository.save(user));
                        }
                        case "6" -> {
                            long id = readId(scanner);
                            if (repository.existsById(id)) {
                                repository.deleteById(id);
                                System.out.println("Удалён");
                            } else System.out.println("Не найден");
                        }
                        case "0" -> { return; }
                        default -> System.out.println("Неизвестная команда");
                    }
                } catch (IllegalArgumentException e) {
                    System.out.println("Ошибка: " + e.getMessage());
                }
            }
        }
    }

    private static long readId(Scanner scanner) {
        System.out.print("ID: ");
        return Long.parseLong(scanner.nextLine().trim());
    }
}

@Entity
@Table(name = "app_users")
class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    protected User() {}
    public User(String name) { setName(name); }
    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) {
        if (name == null || name.isBlank())
            throw new IllegalArgumentException("Имя не должно быть пустым");
        this.name = name.trim();
    }
    @Override
    public String toString() { return id + ": " + name; }
}

interface UserRepository extends JpaRepository<User, Long> {
    @Query("SELECT u FROM User u WHERE LOWER(u.name) = LOWER(:name)")
    List<User> findByName(@Param("name") String name);
}
