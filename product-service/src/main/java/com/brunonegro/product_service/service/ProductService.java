package com.brunonegro.product_service.service;

import com.brunonegro.product_service.dto.BulkDiscountRequestDTO;
import com.brunonegro.product_service.dto.BulkPriceRequestDTO;
import com.brunonegro.product_service.dto.ProductDTO;
import com.brunonegro.product_service.dto.ProductRequestDTO;
import com.brunonegro.product_service.dto.ProductSummaryDTO;
import com.brunonegro.product_service.exception.CategoryNotFoundException;
import com.brunonegro.product_service.exception.InvalidBulkUpdateException;
import com.brunonegro.product_service.exception.InvalidCategoryException;
import com.brunonegro.product_service.exception.ProductNotFoundException;
import com.brunonegro.product_service.mapper.ProductMapper;
import com.brunonegro.product_service.model.Category;
import com.brunonegro.product_service.model.Product;
import com.brunonegro.product_service.repository.ICategoryRepository;
import com.brunonegro.product_service.repository.IProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class ProductService implements IProductService {

    @Autowired
    private IProductRepository productRepository;

    @Autowired
    private ICategoryRepository categoryRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ProductDTO> findAll() {
        return ProductMapper.toDtoList(productRepository.findAll());
    }



    @Override
    @Transactional(readOnly = true)
    public ProductDTO findById(int id) throws ProductNotFoundException {
        return ProductMapper.toDto(findEntityOrThrow(id));
    }

    //Busca varios productos de una; los ids que no existen simplemente no vuelven
    @Override
    @Transactional(readOnly = true)
    public List<ProductDTO> findAllByIds(List<Integer> ids) {
        return ProductMapper.toDtoList(productRepository.findAllById(ids));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDTO findByCode(String code) {
        return productRepository.findByCode(code)
                .map(ProductMapper::toDto)
                .orElseThrow(() -> new ProductNotFoundException("Product not found with code " + code));
    }

    //Filtro solo por categoria: una categoria existente sin productos devuelve lista vacia, no es error
    @Override
    @Transactional(readOnly = true)
    public List<ProductDTO> findAllByCategory(String category) {
        Category categoryFound = categoryRepository.findByName(category.trim().toUpperCase())
                .orElseThrow(() -> new CategoryNotFoundException("Category not found with name " + category));

        return ProductMapper.toDtoList(productRepository.findProductsByCategory(categoryFound));
    }

    @Transactional(readOnly = true)
    public List<ProductDTO> findAllByCategoryAndBrand(String category, String brand) {
        List<ProductDTO> productList = productRepository.findAllByBrandAndCategory_Name(brand.toUpperCase(),category.toUpperCase())
                .stream()
                .map(ProductMapper::toDto)
                .toList();

        if (productList.isEmpty()){
            throw new ProductNotFoundException("No se encontraron productos con esa categoria o marca");
        }
        return productList;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductSummaryDTO> findAllSummary() {
        return ProductMapper.toSummaryDtoList(productRepository.findAll());
    }

    @Override
    @Transactional(readOnly = true)
    public ProductSummaryDTO findSummaryById(int id) {
        return ProductMapper.toSummaryDto(findEntityOrThrow(id));
    }

    @Override
    @Transactional
    public ProductDTO create(ProductRequestDTO request) {
        Category category = findCategoryOrThrow(request.getIdCategory());
        Product saved = productRepository.save(ProductMapper.toEntity(request, category));
        return ProductMapper.toDto(saved);
    }

    @Override
    @Transactional
    public ProductDTO update(int id, ProductRequestDTO request) {
        Product product = findEntityOrThrow(id);
        product.setCode(request.getCode());
        product.setProductName(request.getProductName());
        product.setDescription(request.getDescription());
        product.setUnitPrice(request.getUnitPrice());
        product.setCategory(findCategoryOrThrow(request.getIdCategory()));
        product.setImageUrl(request.getImageUrl());
        product.setBrand(request.getBrand());
        product.setFirstDescount(request.getFirstDescount());
        product.setSecondDescount(request.getSecondDescount());
        product.setThirdDescount(request.getThirdDescount());
        return ProductMapper.toDto(productRepository.save(product));
    }

    @Override
    @Transactional
    public void delete(int id) {
        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }
        productRepository.deleteById(id);
    }

    @Override
    @Transactional
    public int updatePrices(BulkPriceRequestDTO request) {
        Double percentage = request.getPercentage();
        if (percentage == null || !Double.isFinite(percentage) || percentage == 0 || percentage <= -100) {
            throw new InvalidBulkUpdateException("El porcentaje debe ser distinto de 0 y mayor que -100");
        }

        List<Product> products = findBulkTargets(request.getIdCategory(), request.getBrand());
        for (Product product : products) {
            BigDecimal newPrice = adjustPrice(product.getUnitPrice(), percentage);
            //Una rebaja muy grande puede redondear a 0: se rechaza todo el cambio
            if (newPrice.signum() <= 0) {
                throw new InvalidBulkUpdateException("El producto " + product.getCode() + " quedaria sin precio");
            }
            product.setUnitPrice(newPrice);
        }
        productRepository.saveAll(products);
        return products.size();
    }

    @Override
    @Transactional
    public int updateDiscounts(BulkDiscountRequestDTO request) {
        Float first = request.getFirstDescount();
        Float second = request.getSecondDescount();
        Float third = request.getThirdDescount();
        if (first == null && second == null && third == null) {
            throw new InvalidBulkUpdateException("Carga al menos un descuento");
        }
        validateDiscount(first);
        validateDiscount(second);
        validateDiscount(third);

        List<Product> products = findBulkTargets(request.getIdCategory(), request.getBrand());
        for (Product product : products) {
            if (first != null) product.setFirstDescount(first);
            if (second != null) product.setSecondDescount(second);
            if (third != null) product.setThirdDescount(third);
        }
        productRepository.saveAll(products);
        return products.size();
    }

    //Precio de lista nuevo: aplica el porcentaje (positivo sube, negativo baja) y redondea a 2 decimales HALF_UP
    private BigDecimal adjustPrice(BigDecimal price, double percentage) {
        BigDecimal factor = BigDecimal.ONE.add(BigDecimal.valueOf(percentage).movePointLeft(2));
        return price.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    //null significa "no tocar"; la comparacion negada tambien rechaza NaN
    private void validateDiscount(Float discount) {
        if (discount != null && !(discount >= 0 && discount <= 100)) {
            throw new InvalidBulkUpdateException("Los descuentos van de 0 a 100");
        }
    }

    //Productos de una categoria o de una marca (exacta, como el filtro del panel), nunca las dos
    private List<Product> findBulkTargets(Integer idCategory, String brand) {
        boolean byBrand = brand != null && !brand.isBlank();
        if (byBrand == (idCategory != null)) {
            throw new InvalidBulkUpdateException("Elegi una categoria o una marca, solo una");
        }

        //MySQL compara sin distinguir mayusculas y el panel si las distingue: se vuelve a filtrar
        List<Product> products = byBrand
                ? productRepository.findAllByBrand(brand).stream().filter(p -> brand.equals(p.getBrand())).toList()
                : productRepository.findProductsByCategory(findCategoryOrThrow(idCategory));

        if (products.isEmpty()) {
            throw new ProductNotFoundException("No hay productos con esa categoria o marca");
        }
        return products;
    }

    private Product findEntityOrThrow(int id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    //Todo producto necesita una categoria existente
    private Category findCategoryOrThrow(Integer idCategory) {
        if (idCategory == null) {
            throw new InvalidCategoryException("El producto debe tener una categoria (idCategory)");
        }
        return categoryRepository.findById(idCategory)
                .orElseThrow(() -> new CategoryNotFoundException(idCategory));
    }
}
