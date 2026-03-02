package com.studentdb.dao;
import com.studentdb.model.Student;
import java.util.List;
import java.util.Optional;
public interface StudentDao {
    Student save(Student student);
    Optional<Student> findById(Long id);
    List<Student> findAll();
    Student update(Student student);
    boolean deleteById(Long id);
    Optional<Student> findByEmail(String email);
}