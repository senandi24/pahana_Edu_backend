package com.example.Billing_System.Services;

import com.example.Billing_System.Models.Item;
import com.example.Billing_System.Repository.ItemRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;

@Service
public class ItemService {

    @Autowired
    private ItemRepository itemRepository;

    // ADD
    public Item addItem(Item item) {
        return itemRepository.save(item);
    }

    // UPDATE
    public Item updateItem(Long id, Item item) {
        item.setId(id);
        return itemRepository.save(item);
    }

    // DELETE
    public void deleteItem(Long id) {
        itemRepository.deleteById(id);
    }

    // GET BY ID
    public Optional<Item> getItemById(Long id) {
        return itemRepository.findById(id);
    }

    // GET BY NAME
    public Optional<Item> getItemByName(String name) {
        return itemRepository.findByName(name);
    }

    // GET BY CODE
    public Optional<Item> getItemByCode(String code) {
        return itemRepository.findByCode(code);
    }

    // GET ALL
    public List<Item> getAllItems() {
        return itemRepository.findAll();
    }
}