package com.campusswap.controller;
import com.campusswap.DTO.ItemDto;
import com.campusswap.Utils.Result;
import com.campusswap.service.ICategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * <p>
 * 商品分类 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
//@RequestMapping("/category")
public class CategoryController {

    @Autowired
    private ICategoryService categoryService;

    /**
     * 获取商品分类名称
     * @return
     */
    @GetMapping("/categories")
    public Result getCategories() {
        return categoryService.getCategories();
    }

}
