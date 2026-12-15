package repositories;

import utils.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class UserRepository {
    public void create(String email, String password) {
        String sql = "INSERT INTO app_users (email, password) VALUES (?, ?)";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            statement.setString(2, password);
            statement.executeUpdate();
        } catch (SQLException error) {
            if ("23505".equals(error.getSQLState())) {
                throw new IllegalArgumentException(
                        "Пользователь с такой почтой уже зарегистрирован."
                );
            }
            throw new IllegalStateException(
                    "Не удалось сохранить пользователя в базе данных.",
                    error
            );
        }
    }

    public Optional<String> findPasswordByEmail(String email) {
        String sql = "SELECT password FROM app_users WHERE email = ?";

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.of(resultSet.getString("password"));
                }
                return Optional.empty();
            }
        } catch (SQLException error) {
            throw new IllegalStateException(
                    "Не удалось найти пользователя в базе данных.",
                    error
            );
        }
    }
}