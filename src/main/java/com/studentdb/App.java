package com.studentdb;
import com.studentdb.config.DatabaseConfig;
import com.studentdb.dao.StudentDao;
import com.studentdb.dao.StudentDaoImpl;
import com.studentdb.model.Student;
import com.studentdb.service.StudentService;
import javax.sql.DataSource;
import java.util.List;
public class App {
    public static void main(String[] args) {
        // ===== WIRING (what Spring does automatically with @Autowired) =====
        DataSource dataSource = DatabaseConfig.getDataSource();
        StudentDao studentDao = new StudentDaoImpl(dataSource);
        StudentService studentService = new StudentService(studentDao);
        try {
            // ===== CREATE =====
            System.out.println("=== Creating Students ===");
            Student s1 = studentService.createStudent("John", "Doe", "john@example.com", 20);
            System.out.println("Created: " + s1);
            Student s2 = studentService.createStudent("Jane", "Smith", "jane@example.com", 22);
            System.out.println("Created: " + s2);
            // ===== READ ONE =====
            System.out.println("\n=== Find By ID ===");
            Student found = studentService.getStudentById(s1.getId());
            System.out.println("Found: " + found);
            // ===== READ ALL =====
            System.out.println("\n=== All Students ===");
            List<Student> all = studentService.getAllStudents();
            all.forEach(System.out::println);
            // ===== UPDATE =====
            System.out.println("\n=== Updating Student ===");
            Student updated = studentService.updateStudent(
                    s1.getId(), "Johnny", "Doe", "johnny@example.com", 21
            );
            System.out.println("Updated: " + updated);
            // ===== DELETE =====
            System.out.println("\n=== Deleting Student ===");
            studentService.deleteStudent(s2.getId());
            System.out.println("Deleted student with id: " + s2.getId());
            // ===== VERIFY DELETE =====
            System.out.println("\n=== All Students After Delete ===");
            studentService.getAllStudents().forEach(System.out::println);
            // ===== TEST VALIDATION =====
            System.out.println("\n=== Testing Validation ===");
            try {
                studentService.createStudent("", "Test", "test@example.com", 20);
            } catch (IllegalArgumentException e) {
                System.out.println("Validation caught: " + e.getMessage());
            }
            // ===== TEST DUPLICATE EMAIL =====
            System.out.println("\n=== Testing Duplicate Email ===");
            try {
                studentService.createStudent("Another", "John", "johnny@example.com", 25);
            } catch (Exception e) {
                System.out.println("Duplicate caught: " + e.getMessage());
            }
            // ===== TEST NOT FOUND =====
            System.out.println("\n=== Testing Not Found ===");
            try {
                studentService.getStudentById(9999L);
            } catch (Exception e) {
                System.out.println("Not found caught: " + e.getMessage());
            }
        } finally {
            DatabaseConfig.close();
        }
    }
}