package repositories;

import classes.Parents;

import java.util.List;

public interface ParentRepo {
    List<Parents> findAll();

    boolean existsById(int id);

    void save(Parents parent);

    void update(Parents parent);

    void delete(int id);
}