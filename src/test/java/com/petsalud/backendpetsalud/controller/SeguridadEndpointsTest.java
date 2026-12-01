package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.security.SecurityConfig;
import com.petsalud.backendpetsalud.security.UsuarioDetails;
import com.petsalud.backendpetsalud.security.UsuarioDetailsService;
import com.petsalud.backendpetsalud.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Pruebas de la capa web con Spring Security: autenticacion (usuario y contrasena via HTTP Basic)
 * y autorizacion por rol (CLIENTE, VETERINARIO, ADMIN) sobre los endpoints de las entidades clave.
 * Los servicios se simulan con Mockito (@MockBean) para aislar las reglas de seguridad.
 */
@WebMvcTest
@Import(SecurityConfig.class)
@DisplayName("Seguridad de endpoints - autenticacion y roles")
class SeguridadEndpointsTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PasswordEncoder passwordEncoder;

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

    @Nested
    @DisplayName("Autenticacion")
    class Autenticacion {

        @Test
        @DisplayName("Sin credenciales, un endpoint protegido responde 401")
        void sinCredenciales_endpointProtegido_401() throws Exception {
            mockMvc.perform(get("/api/citas/1")).andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Con usuario y contrasena correctos (HTTP Basic) se accede al recurso")
        void credencialesValidas_accede() throws Exception {
            Usuario vet = Usuario.builder().id(2L).email("vet@petsalud.cl")
                    .password(passwordEncoder.encode("Clave2024")).rol(Rol.VETERINARIO).build();
            when(usuarioDetailsService.loadUserByUsername("vet@petsalud.cl")).thenReturn(new UsuarioDetails(vet));
            when(citaService.obtenerCitaPorId(1L)).thenReturn(Optional.of(Cita.builder().id(1L).estado("Agendada").build()));

            mockMvc.perform(get("/api/citas/1").with(httpBasic("vet@petsalud.cl", "Clave2024")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.estado").value("Agendada"));
        }

        @Test
        @DisplayName("Con contrasena incorrecta responde 401")
        void contrasenaIncorrecta_401() throws Exception {
            Usuario vet = Usuario.builder().id(2L).email("vet@petsalud.cl")
                    .password(passwordEncoder.encode("Clave2024")).rol(Rol.VETERINARIO).build();
            when(usuarioDetailsService.loadUserByUsername("vet@petsalud.cl")).thenReturn(new UsuarioDetails(vet));

            mockMvc.perform(get("/api/citas/1").with(httpBasic("vet@petsalud.cl", "otraClave")))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("Con un usuario inexistente responde 401")
        void usuarioInexistente_401() throws Exception {
            when(usuarioDetailsService.loadUserByUsername("nadie@petsalud.cl"))
                    .thenThrow(new UsernameNotFoundException("Usuario no encontrado"));

            mockMvc.perform(get("/api/citas/1").with(httpBasic("nadie@petsalud.cl", "Clave2024")))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("El registro es publico y siempre crea usuarios con rol CLIENTE (evita auto-asignarse ADMIN)")
        void registroPublico_fuerzaRolCliente() throws Exception {
            when(usuarioService.registrarUsuario(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

            mockMvc.perform(post("/api/usuarios/registro")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"nuevo@petsalud.cl\",\"password\":\"Clave2024\",\"nombre\":\"Nuevo\",\"rol\":\"ADMIN\"}"))
                    .andExpect(status().isOk());

            ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
            verify(usuarioService).registrarUsuario(captor.capture());
            assertEquals(Rol.CLIENTE, captor.getValue().getRol());
        }

        @Test
        @DisplayName("La respuesta del registro no expone la contrasena")
        void registro_noExponeContrasena() throws Exception {
            when(usuarioService.registrarUsuario(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

            mockMvc.perform(post("/api/usuarios/registro")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"nuevo@petsalud.cl\",\"password\":\"Clave2024\",\"nombre\":\"Nuevo\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.password").doesNotExist());
        }
    }

    @Nested
    @DisplayName("Citas")
    class Citas {

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("CLIENTE puede agendar una cita")
        void cliente_agendaCita_200() throws Exception {
            when(citaService.agendarCita(eq(10L), eq(2L), any(LocalDateTime.class), eq("Control")))
                    .thenReturn(Cita.builder().id(1L).estado("Agendada").build());

            mockMvc.perform(post("/api/citas")
                            .param("mascotaId", "10").param("veterinarioId", "2")
                            .param("fechaHora", "2030-01-15T10:00:00").param("motivo", "Control"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.estado").value("Agendada"));
        }

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("Horario ocupado: la regla de negocio responde 400 con mensaje claro")
        void horarioOcupado_400() throws Exception {
            when(citaService.agendarCita(anyLong(), anyLong(), any(LocalDateTime.class), anyString()))
                    .thenThrow(new IllegalArgumentException("El veterinario ya tiene una cita en ese horario"));

            mockMvc.perform(post("/api/citas")
                            .param("mascotaId", "10").param("veterinarioId", "2")
                            .param("fechaHora", "2030-01-15T10:00:00").param("motivo", "Control"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("El veterinario ya tiene una cita en ese horario"));
        }

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede cambiar el estado de una cita (403)")
        void cliente_cambiaEstado_403() throws Exception {
            mockMvc.perform(put("/api/citas/1/estado").param("estado", "Completada"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "vet@petsalud.cl", authorities = "VETERINARIO")
        @DisplayName("VETERINARIO puede marcar una cita como Completada")
        void veterinario_cambiaEstado_200() throws Exception {
            when(citaService.actualizarEstadoCita(1L, "Completada"))
                    .thenReturn(Cita.builder().id(1L).estado("Completada").build());

            mockMvc.perform(put("/api/citas/1/estado").param("estado", "Completada"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.estado").value("Completada"));
        }

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede ver la agenda completa de un veterinario (403)")
        void cliente_agendaVeterinario_403() throws Exception {
            mockMvc.perform(get("/api/citas/veterinario/2")).andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("Expedientes medicos")
    class Expedientes {

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede crear registros medicos (403)")
        void cliente_creaRegistro_403() throws Exception {
            mockMvc.perform(post("/api/expedientes").param("mascotaId", "10").param("veterinarioId", "2")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"diagnostico\":\"X\",\"tratamiento\":\"Y\"}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede leer expedientes medicos (403)")
        void cliente_leeExpediente_403() throws Exception {
            mockMvc.perform(get("/api/expedientes/mascota/10")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "vet@petsalud.cl", authorities = "VETERINARIO")
        @DisplayName("VETERINARIO puede crear y consultar registros medicos")
        void veterinario_creaYConsulta_200() throws Exception {
            when(expedienteMedicoService.agregarRegistro(eq(10L), eq(2L), any(ExpedienteMedico.class)))
                    .thenReturn(ExpedienteMedico.builder().id(1L).diagnostico("Gastritis").tratamiento("Dieta").build());
            when(expedienteMedicoService.listarRegistrosPorMascota(10L)).thenReturn(List.of());

            mockMvc.perform(post("/api/expedientes").param("mascotaId", "10").param("veterinarioId", "2")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"diagnostico\":\"Gastritis\",\"tratamiento\":\"Dieta\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.diagnostico").value("Gastritis"));
            mockMvc.perform(get("/api/expedientes/mascota/10")).andExpect(status().isOk());
        }
    }

    @Nested
    @DisplayName("Usuarios, productos y ventas")
    class Administracion {

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede listar ni eliminar usuarios (403)")
        void cliente_gestionUsuarios_403() throws Exception {
            mockMvc.perform(get("/api/usuarios")).andExpect(status().isForbidden());
            mockMvc.perform(delete("/api/usuarios/1")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "admin@petsalud.cl", authorities = "ADMIN")
        @DisplayName("ADMIN puede listar usuarios")
        void admin_listaUsuarios_200() throws Exception {
            when(usuarioService.listarUsuarios()).thenReturn(List.of());
            mockMvc.perform(get("/api/usuarios")).andExpect(status().isOk());
        }

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("CLIENTE puede ver el catalogo pero no crear productos (403)")
        void cliente_productos() throws Exception {
            when(productoService.listarProductos()).thenReturn(List.of());
            mockMvc.perform(get("/api/productos")).andExpect(status().isOk());
            mockMvc.perform(post("/api/productos").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nombre\":\"Collar\",\"stock\":5}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "admin@petsalud.cl", authorities = "ADMIN")
        @DisplayName("ADMIN puede crear productos")
        void admin_creaProducto_200() throws Exception {
            when(productoService.agregarProducto(any(Producto.class)))
                    .thenReturn(Producto.builder().id(1L).nombre("Collar").stock(5).build());
            mockMvc.perform(post("/api/productos").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nombre\":\"Collar\",\"stock\":5}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.nombre").value("Collar"));
        }

        @Test
        @WithMockUser(username = "cliente@petsalud.cl", authorities = "CLIENTE")
        @DisplayName("CLIENTE no puede ver todas las ventas de la clinica (403)")
        void cliente_todasLasVentas_403() throws Exception {
            mockMvc.perform(get("/api/ventas")).andExpect(status().isForbidden());
        }

        @Test
        @WithMockUser(username = "admin@petsalud.cl", authorities = "ADMIN")
        @DisplayName("ADMIN puede ver todas las ventas")
        void admin_todasLasVentas_200() throws Exception {
            when(ventaService.listarTodasLasVentas()).thenReturn(List.of());
            mockMvc.perform(get("/api/ventas")).andExpect(status().isOk());
        }
    }
}
