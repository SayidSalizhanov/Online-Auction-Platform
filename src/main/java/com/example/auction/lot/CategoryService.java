package com.example.auction.lot;

import com.example.auction.exception.AuctionException;
import com.example.auction.lot.domain.Category;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public List<Category> getRoots() {
        return categoryRepository.findByParentIdIsNull();
    }

    public List<Category> getDescendants(Long id) {
        return categoryRepository.findAllDescendants(id);
    }

    public List<Category> getCategoryPath(Long id) {
        return categoryRepository.findCategoryPath(id);
    }

    public Category create(String name, Long parentId) {
        if (parentId != null) {
            categoryRepository.findById(parentId)
                    .orElseThrow(() -> new AuctionException("Parent category not found", HttpStatus.NOT_FOUND));
        }
        return categoryRepository.save(Category.builder().name(name).parentId(parentId).build());
    }

    public void delete(Long id) {
        categoryRepository.deleteById(id);
    }
}
