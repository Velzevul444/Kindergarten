package services;

import classes.Parents;
import repositories.ParentRepo;

import java.util.List;

public class ParentService {
    private final ParentRepo repository;

    public ParentService(ParentRepo repository) {
        this.repository = repository;
    }

    public List<Parents> findAll() {
        return repository.findAll();
    }

    public void create(Parents parent) {
        validate(parent);
        if (repository.existsById(parent.getId())) {
            throw new IllegalArgumentException("Родитель с таким ID уже существует.");
        }

        repository.save(parent);
    }

    public void update(Parents parent) {
        validate(parent);
        repository.update(parent);
    }

    public void delete(int id) {
        repository.delete(id);
    }

    private void validate(Parents parent) {
        if (parent.getId() <= 0) {
            throw new IllegalArgumentException("ID родителя должен быть положительным числом.");
        }
        if (parent.getName() == null || parent.getName().isBlank() || parent.getName().length() > 100) {
            throw new IllegalArgumentException("Укажите имя родителя длиной не более 100 символов.");
        }
        if (parent.getEmail() == null || parent.getEmail().isBlank()
                || parent.getEmail().length() > 150
                || !parent.getEmail().contains("@")
                || parent.getEmail().contains(" ")) {
            throw new IllegalArgumentException("Укажите корректный адрес электронной почты длиной не более 150 символов.");
        }
        if (parent.getPhone() == null || parent.getPhone().isBlank() || parent.getPhone().length() > 30) {
            throw new IllegalArgumentException("Укажите телефон длиной не более 30 символов.");
        }
    }
}
