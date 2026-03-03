package com.studentdb.dao;
import com.studentdb.config.DatabaseConfig;
import com.studentdb.exception.DatabaseException;
import com.studentdb.exception.DuplicateEntityException;
import com.studentdb.model.Student;
import javax.sql.DataSource;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
public class StudentDaoImpl implements StudentDao {
    private final DataSource dataSource;
    public StudentDaoImpl(DataSource dataSource) {
        this.dataSource = dataSource;
    }
    // ==================== ROW MAPPER ====================
    private Student mapRowToStudent(ResultSet rs) throws SQLException {
        Student student = new Student();
        student.setId(rs.getLong("id"));
        student.setFirstName(rs.getString("first_name"));
        student.setLastName(rs.getString("last_name"));
        student.setEmail(rs.getString("email"));
        student.setAge(rs.getInt("age"));
        student.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        student.setUpdatedAt(rs.getTimestamp("updated_at").toLocalDateTime());
        return student;
    }
    // ==================== SAVE ====================
    @Override
    public Student save(Student student) {
        String sql = "INSERT INTO students (first_name, last_name, email, age) " +
                "VALUES (?, ?, ?, ?)";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, student.getFirstName());
            stmt.setString(2, student.getLastName());
            stmt.setString(3, student.getEmail());
            stmt.setInt(4, student.getAge());
            int rowsAffected = stmt.executeUpdate();
            if (rowsAffected == 0) {
                throw new DatabaseException("Failed to save student, no rows affected");
            }
            // Get the auto-generated ID from the database
            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    student.setId(generatedKeys.getLong(1));
                } else {
                    throw new DatabaseException("Failed to save student, no ID generated");
                }
            }
            return student;
        } catch (SQLException e) {
            // PostgreSQL error code 23505 = unique constraint violation
            if ("23505".equals(e.getSQLState())) {
                throw new DuplicateEntityException(
                        "Student with email " + student.getEmail() + " already exists", e
                );
            }
            throw new DatabaseException("Failed to save student", e);
        }
    }

    // ==================== FIND BY ID ====================
    @Override
    public Optional<Student> findById(Long id) {
        String sql = "SELECT id, first_name, last_name, email, age, created_at, updated_at " +
                "FROM students WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToStudent(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to find student with id: " + id, e);
        }
    }

    // ==================== FIND ALL ====================
    @Override
    public List<Student> findAll() {
        String sql = "SELECT id, first_name, last_name, email, age, created_at, updated_at " +
                "FROM students";
        List<Student> students = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                students.add(mapRowToStudent(rs));
            }
            return students;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to retrieve students", e);
        }
    }

    // ==================== UPDATE ====================
    @Override
    public Student update(Student student) {
        String sql = "UPDATE students SET first_name = ?, last_name = ?, email = ?, age = ?, " +
                "updated_at = CURRENT_TIMESTAMP WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, student.getFirstName());
            stmt.setString(2, student.getLastName());
            stmt.setString(3, student.getEmail());
            stmt.setInt(4, student.getAge());
            stmt.setLong(5, student.getId());
            int rowsAffected = stmt.executeUpdate();
            if (rowsAffected == 0) {
                throw new DatabaseException("Student with id " + student.getId() + " not found for update");
            }
            // Return the updated student by fetching it fresh from DB
            return findById(student.getId())
                    .orElseThrow(() -> new DatabaseException("Failed to retrieve student after update"));
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                throw new DuplicateEntityException(
                        "Student with email " + student.getEmail() + " already exists", e
                );
            }
            throw new DatabaseException("Failed to update student", e);
        }
    }

    // ==================== DELETE ====================
    @Override
    public boolean deleteById(Long id) {
        String sql = "DELETE FROM students WHERE id = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, id);
            int rowsAffected = stmt.executeUpdate();
            return rowsAffected > 0;
        } catch (SQLException e) {
            throw new DatabaseException("Failed to delete student with id: " + id, e);
        }
    }

    // ==================== FIND BY EMAIL ====================
    @Override
    public Optional<Student> findByEmail(String email) {
        String sql = "SELECT id, first_name, last_name, email, age, created_at, updated_at " +
                "FROM students WHERE email = ?";
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRowToStudent(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to find student with email: " + email, e);
        }
    }
}