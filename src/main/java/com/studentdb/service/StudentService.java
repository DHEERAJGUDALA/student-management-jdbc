package com.studentdb.service;
import com.studentdb.dao.StudentDao;
import com.studentdb.exception.EntityNotFoundException;
import com.studentdb.model.Student;
import java.util.List;
public class StudentService {
    private final StudentDao studentDao;
    // Constructor Injection — same pattern as the DAO
    public StudentService(StudentDao studentDao) {
        this.studentDao = studentDao;
    }
    public Student createStudent(String firstName, String lastName, String email, int age) {
        // ===== Input Validation (boundary enforcement) =====
        validateName(firstName, "First name");
        validateName(lastName, "Last name");
        validateEmail(email);
        validateAge(age);
        // Normalize data before saving
        Student student = new Student(
                firstName.trim(),
                lastName.trim(),
                email.trim().toLowerCase(),
                age
        );
        return studentDao.save(student);
    }
    public Student getStudentById(Long id) {
        return studentDao.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Student with id " + id + " not found"
                ));
    }
    public List<Student> getAllStudents() {
        return studentDao.findAll();
    }
    public Student updateStudent(Long id, String firstName, String lastName, String email, int age) {
        // First verify the student exists
        Student existing = getStudentById(id);
        // Validate new values
        validateName(firstName, "First name");
        validateName(lastName, "Last name");
        validateEmail(email);
        validateAge(age);
        // Update fields
        existing.setFirstName(firstName.trim());
        existing.setLastName(lastName.trim());
        existing.setEmail(email.trim().toLowerCase());
        existing.setAge(age);
        return studentDao.update(existing);
    }
    public void deleteStudent(Long id) {
        // Business decision: deleting non-existent student IS an error
        boolean deleted = studentDao.deleteById(id);
        if (!deleted) {
            throw new EntityNotFoundException("Student with id " + id + " not found");
        }
    }
    // ==================== PRIVATE VALIDATION METHODS ====================
    private void validateName(String name, String fieldName) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException(fieldName + " cannot be null or empty");
        }
        if (name.trim().length() > 50) {
            throw new IllegalArgumentException(fieldName + " cannot exceed 50 characters");
        }
    }
    private void validateEmail(String email) {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("Email cannot be null or empty");
        }
        // Basic email validation — in production, use a library or regex
        if (!email.contains("@") || !email.contains(".")) {
            throw new IllegalArgumentException("Invalid email format: " + email);
        }
        if (email.trim().length() > 100) {
            throw new IllegalArgumentException("Email cannot exceed 100 characters");
        }
    }
    private void validateAge(int age) {
        if (age < 16 || age > 100) {
            throw new IllegalArgumentException("Age must be between 16 and 100");
        }
    }
}