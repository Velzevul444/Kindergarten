import java.util.*;

public class Main {
    public static void main(String[] args) {
        StudentRepository repo = new StudentRepository();
        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.println("Имя студента или 0 для выхода:");
                if (!scanner.hasNextLine()) break;
                String name = scanner.nextLine().trim();
                if (name.equals("0")) break;
                if (name.isBlank()) {
                    System.out.println("Введите непустое имя");
                    continue;
                }
                repo.save(new Student(name));
                repo.findAll().forEach(System.out::println);
            }
        }
    }
}

class Student {
    private String name;
    public Student(String name) { setName(name); }
    public String getName() { return name; }
    public void setName(String name) {
        if (name == null || name.isBlank())
            throw new IllegalArgumentException("Имя обязательно");
        this.name = name.trim();
    }
    public String toString() { return name; }
}

class StudentRepository {
    private final List<Student> data = new ArrayList<>();
    public void save(Student student) { data.add(student); }
    public List<Student> findAll() { return new ArrayList<>(data); }
}
