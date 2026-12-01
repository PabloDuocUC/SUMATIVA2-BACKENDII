package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de Producto (apoyo a Venta): inventario, categorias y alertas de stock bajo.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Producto (inventario de Venta) - ProductoServiceImpl")
class ProductoServiceImplTest {

    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private ProductoServiceImpl productoService;

    private Producto producto(String nombre, String categoria, int stock) {
        return Producto.builder().nombre(nombre).categoria(categoria).precio(new BigDecimal("1000")).stock(stock).build();
    }

    @Test
    @DisplayName("Agrega un producto nuevo al inventario")
    void agregarProducto_nuevo_seGuarda() {
        Producto p = producto("Antiparasitario", "Medicamentos", 20);
        when(productoRepository.findByNombre("Antiparasitario")).thenReturn(Optional.empty());
        when(productoRepository.save(p)).thenReturn(p);

        assertSame(p, productoService.agregarProducto(p));
    }

    @Test
    @DisplayName("Rechaza un producto con nombre duplicado")
    void agregarProducto_duplicado_lanzaExcepcion() {
        Producto p = producto("Antiparasitario", "Medicamentos", 20);
        when(productoRepository.findByNombre("Antiparasitario")).thenReturn(Optional.of(p));

        assertThrows(IllegalArgumentException.class, () -> productoService.agregarProducto(p));
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Alerta de reabastecimiento: lista productos con stock bajo el umbral")
    void listarProductosConStockBajo_retornaProductosBajoUmbral() {
        when(productoRepository.findByStockLessThan(5)).thenReturn(List.of(producto("Collar", "Accesorios", 2)));

        List<Producto> bajos = productoService.listarProductosConStockBajo(5);

        assertEquals(1, bajos.size());
        assertTrue(bajos.get(0).getStock() < 5);
    }

    @Test
    @DisplayName("Filtra productos por categoria")
    void listarProductosPorCategoria_retornaSoloEsaCategoria() {
        when(productoRepository.findByCategoria("Alimentos")).thenReturn(List.of(producto("Alimento", "Alimentos", 5)));

        assertEquals("Alimentos", productoService.listarProductosPorCategoria("Alimentos").get(0).getCategoria());
    }

    @Test
    @DisplayName("Actualiza el stock de un producto existente")
    void actualizarProducto_existente_actualizaStock() {
        Producto existente = producto("Collar", "Accesorios", 1);
        when(productoRepository.findById(1L)).thenReturn(Optional.of(existente));
        when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

        Producto actualizado = productoService.actualizarProducto(1L, producto("Collar", "Accesorios", 30));

        assertEquals(30, actualizado.getStock());
    }

    @Test
    @DisplayName("Actualizar un producto inexistente lanza excepcion")
    void actualizarProducto_inexistente_lanzaExcepcion() {
        when(productoRepository.findById(9L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> productoService.actualizarProducto(9L, producto("X", "Y", 1)));
    }

    @Test
    @DisplayName("Obtiene, lista y elimina productos")
    void obtenerListarEliminar_invocanRepositorio() {
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto("Collar", "Accesorios", 1)));
        when(productoRepository.findAll()).thenReturn(List.of(producto("Collar", "Accesorios", 1)));

        assertTrue(productoService.obtenerProductoPorId(1L).isPresent());
        assertEquals(1, productoService.listarProductos().size());
        productoService.eliminarProducto(1L);
        verify(productoRepository).deleteById(1L);
    }
}
