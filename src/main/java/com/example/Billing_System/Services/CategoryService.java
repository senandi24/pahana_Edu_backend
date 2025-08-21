package com.example.Billing_System.Services;

import com.example.Billing_System.Models.Category;
import com.example.Billing_System.Repository.CategoryRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class CategoryService {

    @Autowired
    private CategoryRepository categoryRepository;

    // ADD
    public Category addCategory(Category category) {
        return categoryRepository.save(category);
    }

    // UPDATE
    public Category updateCategory(Long id, Category category) {
        category.setId(id);
        return categoryRepository.save(category);
    }

    // DELETE
    public void deleteCategory(Long id) {
        categoryRepository.deleteById(id);
    }

    // GET BY ID
    public Optional<Category> getCategoryById(Long id) {
        return categoryRepository.findById(id);
    }

    // GET BY NAME
    public Optional<Category> getCategoryByName(String name) {
        return categoryRepository.findByName(name);
    }

    // GET ALL
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }
}