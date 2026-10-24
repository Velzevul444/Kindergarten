package services;

import classes.Enrollment;
import exceptions.BusinessException;
import exceptions.EntityNotFound;
import repositories.EnrollmentRepo;
import repositories.ParentRepo;

import java.util.List;

public class EnrollService {
    private final EnrollmentRepo repository;
    private final ParentRepo parentRepository;

    public EnrollService(EnrollmentRepo repository, ParentRepo parentRepository) {
        this.repository = repository;
        this.parentRepository = parentRepository;
    }

    public void create(Enrollment enrollment) {
        if (enrollment.getChildName() == null
                || enrollment.getChildName().isBlank()) {
            throw new BusinessException(
                    "Имя ребёнка не может быть пустым."
            );
        }

        if (repository.findById(enrollment.getId()) != null) {
            throw new BusinessException(
                    "Заявление с таким ID уже существует."
            );
        }

        if (!parentRepository.existsById(enrollment.getParentId())) {
            throw new BusinessException(
                "Родитель с таким ID не найден."
            );
        }

        repository.save(enrollment);
    }

    public List<Enrollment> findAll() {
        return repository.findAll();
    }

    public Enrollment findById(int id) {
        Enrollment enrollment = repository.findById(id);

        if (enrollment == null) {
            throw new EntityNotFound(
                    "Заявление с таким ID не найдено."
            );
        }

        return enrollment;
    }

    public void update(Enrollment enrollment) {
        findById(enrollment.getId());

        if (enrollment.getChildName() == null
                || enrollment.getChildName().isBlank()) {
            throw new BusinessException(
                    "Имя ребёнка не может быть пустым."
            );
        }

        repository.update(enrollment);
    }

    public void delete(int id) {
        findById(id);
        repository.delete(id);
    }
}