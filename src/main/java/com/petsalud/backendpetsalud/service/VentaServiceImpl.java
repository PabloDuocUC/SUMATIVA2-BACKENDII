package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import com.petsalud.backendpetsalud.service.VentaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class VentaServiceImpl implements VentaService {

    @Autowired
    private VentaRepository ventaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Override
    @Transactional
    public Venta realizarVenta(Long usuarioId, List<Long> productosIds) {
        if (productosIds == null || productosIds.isEmpty()) {
            throw new IllegalArgumentException("La venta debe incluir al menos un producto");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));

        // Cantidad solicitada por producto (un id repetido = mas de una unidad)
        Map<Long, Long> cantidades = productosIds.stream()
                .collect(Collectors.groupingBy(Function.identity(), LinkedHashMap::new, Collectors.counting()));

        List<Producto> encontrados = productoRepository.findAllById(cantidades.keySet());
        if (encontrados.size() != cantidades.size()) {
            throw new IllegalArgumentException("Algunos productos no fueron encontrados");
        }
        Map<Long, Producto> porId = encontrados.stream()
                .collect(Collectors.toMap(Producto::getId, Function.identity()));

        // 1) Validar stock de TODOS los productos antes de modificar alguno
        for (Map.Entry<Long, Long> item : cantidades.entrySet()) {
            Producto producto = porId.get(item.getKey());
            int stock = producto.getStock() == null ? 0 : producto.getStock();
            if (stock < item.getValue()) {
                throw new IllegalArgumentException("El producto " + producto.getNombre() + " no tiene stock disponible");
            }
        }

        // 2) Descontar stock y calcular el total
        BigDecimal total = BigDecimal.ZERO;
        List<Producto> productosVendidos = new ArrayList<>();
        for (Map.Entry<Long, Long> item : cantidades.entrySet()) {
            Producto producto = porId.get(item.getKey());
            int unidades = item.getValue().intValue();
            producto.setStock(producto.getStock() - unidades);
            productoRepository.save(producto);
            total = total.add(producto.getPrecio().multiply(BigDecimal.valueOf(unidades)));
            for (int i = 0; i < unidades; i++) {
                productosVendidos.add(producto);
            }
        }

        Venta venta = Venta.builder()
                .usuario(usuario)
                .productos(productosVendidos)
                .total(total)
                .fecha(LocalDateTime.now())
                .build();

        return ventaRepository.save(venta);
    }

    @Override
    public Optional<Venta> obtenerVentaPorId(Long id) {
        return ventaRepository.findById(id);
    }

    @Override
    public List<Venta> listarVentasPorUsuario(Long usuarioId) {
        return ventaRepository.findByUsuarioId(usuarioId);
    }

    @Override
    public List<Venta> listarTodasLasVentas() {
        return ventaRepository.findAll();
    }
}

