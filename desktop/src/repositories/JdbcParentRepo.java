package repositories;

import classes.Parents;
import utils.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class JdbcParentRepo implements ParentRepo {
    @Override
    public List<Parents> findAll() {
        String sql = "SELECT id, name, email, phone FROM parents ORDER BY id";
        List<Parents> parents = new ArrayList<>();

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                parents.add(toParent(resultSet));
            }
            return parents;
        } catch (SQLException error) {
            throw databaseError(error);
        }
    }

    @Override
    public boolean existsById(int id) {
        String sql = "SELECT 1 FROM parents WHERE id = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException error) {
            throw databaseError(error);
        }
    }

    @Override
    public void save(Parents parent) {
        String sql = "INSERT INTO parents (id, name, email, phone) VALUES (?, ?, ?, ?)";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, parent.getId());
            statement.setString(2, parent.getName());
            statement.setString(3, parent.getEmail());
            statement.setString(4, parent.getPhone());
            statement.executeUpdate();
        } catch (SQLException error) {
            if ("23505".equals(error.getSQLState())) {
                throw new IllegalStateException(
                        "Родитель с таким ID, адресом электронной почты или телефоном уже существует.",
                        error
                );
            }
            throw databaseError(error);
        }
    }

    @Override
    public void update(Parents parent) {
        String sql = "UPDATE parents SET name = ?, email = ?, phone = ? WHERE id = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, parent.getName());
            statement.setString(2, parent.getEmail());
            statement.setString(3, parent.getPhone());
            statement.setInt(4, parent.getId());
            if (statement.executeUpdate() == 0) {
                throw new IllegalStateException("Родитель не найден: возможно, он уже удалён.");
            }
        } catch (SQLException error) {
            if ("23505".equals(error.getSQLState())) {
                throw new IllegalStateException(
                        "Родитель с таким адресом электронной почты или телефоном уже существует.",
                        error
                );
            }
            throw databaseError(error);
        }
    }

    @Override
    public void delete(int id) {
        String sql = "DELETE FROM parents WHERE id = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            if (statement.executeUpdate() == 0) {
                throw new IllegalStateException("Родитель не найден: возможно, он уже удалён.");
            }
        } catch (SQLException error) {
            if ("23503".equals(error.getSQLState())) {
                throw new IllegalStateException(
                        "Нельзя удалить родителя, пока с ним связаны заявления.",
                        error
                );
            }
            throw databaseError(error);
        }
    }

    private Parents toParent(ResultSet resultSet) throws SQLException {
        return new Parents(
                resultSet.getString("name"),
                resultSet.getInt("id"),
                resultSet.getString("email"),
                resultSet.getString("phone")
        );
    }

    private RuntimeException databaseError(SQLException error) {
        return new IllegalStateException(
                "Не удалось выполнить операцию с базой данных. Проверьте подключение и введённые данные.",
                error
        );
    }
}