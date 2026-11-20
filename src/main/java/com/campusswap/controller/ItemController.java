package com.campusswap.controller;


import com.campusswap.DTO.ItemDto;
import com.campusswap.DTO.ItemPublishDto;
import com.campusswap.Utils.Result;
import com.campusswap.service.IItemService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * <p>
 * 商品 前端控制器
 * </p>
 *
 * @author 
 * @since 2026-11-11
 */
@RestController
//@RequestMapping("/item")
public class ItemController {

    @Autowired
    private IItemService itemService;
    /**
     * 根据分类获取商品列表
     * @param itemDto
     * @return
     */
    @GetMapping("/commodities")
    public Result getCommodities(ItemDto itemDto) {
        return itemService.getCommodities(itemDto);
    }

    /**
     * 根据商品 ID获取商品详情
     * @param id
     * @return
     */
    @GetMapping("/commodities/{id}")
    public Result getCommodityById(@PathVariable Long id) {
        return itemService.getCommodityById(id);
    }

    /**
     * 发布商品
     */
    @PostMapping("/commodities")
    public Result publishCommodity(@RequestBody ItemPublishDto itemPublishDto) {
        return itemService.publishCommodity(itemPublishDto);
    }

    /**
     * 编辑商品
     */
    @PutMapping("/commodities/{id}")
    public Result updateCommodity(@PathVariable Long id, @RequestBody ItemPublishDto itemPublishDto) {
        return itemService.updateCommodity(id,itemPublishDto);
    }

    /**
     * 更新商品状态
     */
    @PatchMapping("/commodities/{id}/status")
    public Result updateCommodityStatus(@PathVariable Long id, @RequestParam(required = false) String status) {
        return itemService.updateCommodityStatus(id,status);
    }

    /**
     * 删除商品
     */
    @DeleteMapping("/commodities/{id}")
    public Result deleteCommodity(@PathVariable Integer id) {
        return itemService.deleteCommodity(id);
    }

    /**
     * 我发布的商品列表
     */
    @GetMapping("/users/me/commodities")
    public Result getMyCommodities(@RequestParam(required = false) String status
            , @RequestParam(defaultValue = "1") Integer page, @RequestParam(defaultValue = "50") Integer size) {
        return itemService.getMyCommodities(status, page, size);
    }





}
