import java.util.*;

public class Main {
    public static void main(String[] args) {
        StudentRepository repo = new StudentRepository();
        Student student = new Student(1, "Анна");
        repo.save(student);
        student.setName("Анна Иванова");
        repo.save(student);
        System.out.println(repo.findById(1));
        System.out.println(repo.findAll());
        repo.deleteById(1);
    }
}

class Student {
    private final long id;
    private String name;
    public Student(long id, String name) {
        this.id = id;
        setName(name);
    }
    public long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) {
        if (name == null || name.isBlank())
            throw new IllegalArgumentException("Имя обязательно");
        this.name = name.trim();
    }
    public String toString() { return id + ": " + name; }
}

class StudentRepository {
    private final Map<Long, Student> data = new LinkedHashMap<>();
    public void save(Student student) {
        data.put(student.getId(), student);
    }
    public Optional<Student> findById(long id) {
        return Optional.ofNullable(data.get(id));
    }
    public List<Student> findAll() {
        return new ArrayList<>(data.values());
    }
    public void deleteById(long id) { data.remove(id); }
}
