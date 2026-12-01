package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de Venta: registro de transacciones asociadas a un cliente,
 * vinculo con productos, calculo del total y control de stock.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Venta - VentaServiceImpl")
class VentaServiceImplTest {

    @Mock
    private VentaRepository ventaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private ProductoRepository productoRepository;

    @InjectMocks
    private VentaServiceImpl ventaService;

    private Usuario cliente;
    private Producto alimento;
    private Producto collar;

    @BeforeEach
    void setUp() {
        cliente = Usuario.builder().id(1L).email("ana@petsalud.cl").nombre("Ana").rol(Rol.CLIENTE).build();
        alimento = Producto.builder().id(100L).nombre("Alimento 3kg").categoria("Alimentos")
                .precio(new BigDecimal("15990")).stock(10).build();
        collar = Producto.builder().id(200L).nombre("Collar").categoria("Accesorios")
                .precio(new BigDecimal("4990")).stock(1).build();
    }

    @Test
    @DisplayName("Registra la venta asociada al cliente, con sus productos, total y fecha; descuenta stock")
    void realizarVenta_valida_calculaTotalYDescuentaStock() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(anyIterable())).thenReturn(List.of(alimento, collar));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

        Venta venta = ventaService.realizarVenta(1L, List.of(100L, 200L));

        assertAll(
                () -> assertSame(cliente, venta.getUsuario()),
                () -> assertEquals(2, venta.getProductos().size()),
                () -> assertEquals(0, new BigDecimal("20980").compareTo(venta.getTotal())),
                () -> assertNotNull(venta.getFecha()),
                () -> assertEquals(9, alimento.getStock()),
                () -> assertEquals(0, collar.getStock())
        );
        verify(productoRepository, times(2)).save(any(Producto.class));
    }

    @Test
    @DisplayName("Permite comprar dos unidades del mismo producto (ids repetidos)")
    void realizarVenta_productoRepetido_cobraYDescuentaCadaUnidad() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(anyIterable())).thenReturn(List.of(alimento));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

        Venta venta = ventaService.realizarVenta(1L, List.of(100L, 100L));

        assertEquals(0, new BigDecimal("31980").compareTo(venta.getTotal()));
        assertEquals(2, venta.getProductos().size());
        assertEquals(8, alimento.getStock());
    }

    @Test
    @DisplayName("Rechaza la venta si se piden mas unidades que el stock disponible y no descuenta nada")
    void realizarVenta_stockInsuficiente_lanzaExcepcionSinModificarStock() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(anyIterable())).thenReturn(List.of(collar));

        assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(1L, List.of(200L, 200L)));
        assertEquals(1, collar.getStock());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rechaza la venta de un producto sin stock")
    void realizarVenta_productoSinStock_lanzaExcepcion() {
        collar.setStock(0);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(anyIterable())).thenReturn(List.of(collar));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(1L, List.of(200L)));
        assertTrue(ex.getMessage().contains("stock"));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Si un producto de la lista no tiene stock, no se descuenta stock de los demas")
    void realizarVenta_unProductoSinStock_noModificaElRestoDelStock() {
        collar.setStock(0);
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(anyIterable())).thenReturn(new ArrayList<>(List.of(alimento, collar)));

        assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(1L, List.of(100L, 200L)));
        assertEquals(10, alimento.getStock(), "No debe quedar stock descontado de una venta rechazada");
        verify(productoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rechaza la venta si el cliente no existe")
    void realizarVenta_usuarioInexistente_lanzaExcepcion() {
        when(usuarioRepository.findById(9L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(9L, List.of(100L)));
        assertEquals("Usuario no encontrado", ex.getMessage());
    }

    @Test
    @DisplayName("Rechaza la venta si algun producto no existe")
    void realizarVenta_productoInexistente_lanzaExcepcion() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(productoRepository.findAllById(anyIterable())).thenReturn(List.of(alimento));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(1L, List.of(100L, 999L)));
        assertEquals("Algunos productos no fueron encontrados", ex.getMessage());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rechaza una venta sin productos")
    void realizarVenta_sinProductos_lanzaExcepcion() {
        lenient().when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));

        assertThrows(IllegalArgumentException.class, () -> ventaService.realizarVenta(1L, List.of()));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Lista las ventas de un cliente")
    void listarVentasPorUsuario_retornaVentasDelCliente() {
        Venta v = Venta.builder().id(1L).usuario(cliente).total(BigDecimal.TEN).build();
        when(ventaRepository.findByUsuarioId(1L)).thenReturn(List.of(v));

        List<Venta> ventas = ventaService.listarVentasPorUsuario(1L);

        assertEquals(1, ventas.size());
        assertEquals(1L, ventas.get(0).getUsuario().getId());
    }

    @Test
    @DisplayName("Obtiene una venta por id y lista todas las ventas")
    void obtenerYListarVentas_retornanDatosDelRepositorio() {
        Venta v = Venta.builder().id(1L).build();
        when(ventaRepository.findById(1L)).thenReturn(Optional.of(v));
        when(ventaRepository.findAll()).thenReturn(List.of(v));

        assertTrue(ventaService.obtenerVentaPorId(1L).isPresent());
        assertEquals(1, ventaService.listarTodasLasVentas().size());
    }
}
