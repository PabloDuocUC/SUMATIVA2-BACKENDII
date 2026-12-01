package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.*;
import com.petsalud.backendpetsalud.security.SecurityConfig;
import com.petsalud.backendpetsalud.security.UsuarioDetailsService;
import com.petsalud.backendpetsalud.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la capa REST de las entidades abordadas (Cita, Mascota, ExpedienteMedico, Venta,
 * Producto y Usuario): verifican que cada endpoint delegue en su servicio y responda el codigo
 * HTTP esperado (200, 204 o 404). Se ejecutan como ADMIN para aislar la logica del controlador
 * de las reglas de rol, que se prueban en SeguridadEndpointsTest.
 */
@WebMvcTest
@Import(SecurityConfig.class)
@WithMockUser(username = "admin@petsalud.cl", authorities = "ADMIN")
@DisplayName("Controladores REST de las entidades")
class ControladoresEntidadesTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UsuarioDetailsService usuarioDetailsService;
    @MockBean
    private CitaService citaService;
    @MockBean
    private UsuarioService usuarioService;
    @MockBean
    private MascotaService mascotaService;
    @MockBean
    private ExpedienteMedicoService expedienteMedicoService;
    @MockBean
    private VentaService ventaService;
    @MockBean
    private ProductoService productoService;
    @MockBean
    private NotificacionService notificacionService;
    @MockBean
    private RecompensaService recompensaService;

    @Test
    @DisplayName("Citas: consultar, cancelar y listar por mascota, veterinario y rango de fechas")
    void citas_endpoints() throws Exception {
        when(citaService.obtenerCitaPorId(9L)).thenReturn(Optional.empty());
        when(citaService.listarCitasPorMascota(10L)).thenReturn(List.of(Cita.builder().id(1L).build()));
        when(citaService.listarCitasPorVeterinario(2L)).thenReturn(List.of());
        when(citaService.listarCitasEntreFechas(any(LocalDateTime.class), any(LocalDateTime.class))).thenReturn(List.of());

        mockMvc.perform(get("/api/citas/9")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/citas/1")).andExpect(status().isNoContent());
        verify(citaService).cancelarCita(1L);
        mockMvc.perform(get("/api/citas/mascota/10")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/citas/veterinario/2")).andExpect(status().isOk());
        mockMvc.perform(get("/api/citas/entre-fechas")
                        .param("inicio", "2030-01-01T08:00:00").param("fin", "2030-01-01T18:00:00"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Mascotas: registrar, consultar, actualizar, eliminar y listar por propietario")
    void mascotas_endpoints() throws Exception {
        Mascota m = Mascota.builder().id(10L).nombre("Firulais").especie("Perro").build();
        when(mascotaService.registrarMascota(any(Mascota.class), eq(1L))).thenReturn(m);
        when(mascotaService.obtenerMascotaPorId(10L)).thenReturn(Optional.of(m));
        when(mascotaService.obtenerMascotaPorId(99L)).thenReturn(Optional.empty());
        when(mascotaService.actualizarMascota(eq(10L), any(Mascota.class))).thenReturn(m);
        when(mascotaService.listarMascotasPorPropietario(1L)).thenReturn(List.of(m));
        String json = "{\"nombre\":\"Firulais\",\"especie\":\"Perro\"}";

        mockMvc.perform(post("/api/mascotas/propietario/1").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nombre").value("Firulais"));
        mockMvc.perform(get("/api/mascotas/10")).andExpect(status().isOk());
        mockMvc.perform(get("/api/mascotas/99")).andExpect(status().isNotFound());
        mockMvc.perform(put("/api/mascotas/10").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/mascotas/10")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/mascotas/propietario/1")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("Expedientes: consultar por id (200/404) y eliminar")
    void expedientes_endpoints() throws Exception {
        when(expedienteMedicoService.obtenerRegistroPorId(1L))
                .thenReturn(Optional.of(ExpedienteMedico.builder().id(1L).diagnostico("Otitis").build()));
        when(expedienteMedicoService.obtenerRegistroPorId(2L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/api/expedientes/1")).andExpect(status().isOk()).andExpect(jsonPath("$.diagnostico").value("Otitis"));
        mockMvc.perform(get("/api/expedientes/2")).andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/expedientes/1")).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Ventas: registrar, consultar por id (200/404) y listar por cliente")
    void ventas_endpoints() throws Exception {
        Venta v = Venta.builder().id(1L).total(new BigDecimal("15990")).build();
        when(ventaService.realizarVenta(eq(1L), anyList())).thenReturn(v);
        when(ventaService.obtenerVentaPorId(1L)).thenReturn(Optional.of(v));
        when(ventaService.obtenerVentaPorId(2L)).thenReturn(Optional.empty());
        when(ventaService.listarVentasPorUsuario(1L)).thenReturn(List.of(v));

        mockMvc.perform(post("/api/ventas").param("usuarioId", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("[100, 200]"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.total").value(15990));
        mockMvc.perform(get("/api/ventas/1")).andExpect(status().isOk());
        mockMvc.perform(get("/api/ventas/2")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/ventas/usuario/1")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Productos: consultar, actualizar, eliminar, filtrar por categoria y stock bajo")
    void productos_endpoints() throws Exception {
        Producto p = Producto.builder().id(1L).nombre("Collar").categoria("Accesorios").stock(2).build();
        when(productoService.obtenerProductoPorId(1L)).thenReturn(Optional.of(p));
        when(productoService.obtenerProductoPorId(2L)).thenReturn(Optional.empty());
        when(productoService.actualizarProducto(eq(1L), any(Producto.class))).thenReturn(p);
        when(productoService.listarProductosPorCategoria("Accesorios")).thenReturn(List.of(p));
        when(productoService.listarProductosConStockBajo(5)).thenReturn(List.of(p));

        mockMvc.perform(get("/api/productos/1")).andExpect(status().isOk());
        mockMvc.perform(get("/api/productos/2")).andExpect(status().isNotFound());
        mockMvc.perform(put("/api/productos/1").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Collar\",\"stock\":2}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/productos/1")).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/productos/categoria").param("categoria", "Accesorios")).andExpect(status().isOk());
        mockMvc.perform(get("/api/productos/stock-bajo").param("cantidad", "5"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].stock").value(2));
    }

    @Test
    @DisplayName("Usuarios: consultar (200/404), actualizar y eliminar")
    void usuarios_endpoints() throws Exception {
        Usuario u = Usuario.builder().id(1L).email("ana@petsalud.cl").nombre("Ana").rol(Rol.CLIENTE).build();
        when(usuarioService.obtenerUsuarioPorId(1L)).thenReturn(Optional.of(u));
        when(usuarioService.obtenerUsuarioPorId(2L)).thenReturn(Optional.empty());
        when(usuarioService.actualizarUsuario(eq(1L), any(Usuario.class))).thenReturn(u);

        mockMvc.perform(get("/api/usuarios/1")).andExpect(status().isOk()).andExpect(jsonPath("$.email").value("ana@petsalud.cl"));
        mockMvc.perform(get("/api/usuarios/2")).andExpect(status().isNotFound());
        mockMvc.perform(put("/api/usuarios/1").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Ana\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/usuarios/1")).andExpect(status().isNoContent());
    }
}
