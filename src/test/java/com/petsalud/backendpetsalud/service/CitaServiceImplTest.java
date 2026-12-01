package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.CitaRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de la logica de negocio de Cita.
 * Requerimientos verificados: programacion correcta (estado inicial "Agendada"),
 * control de horarios del veterinario, cambio de estados y relacion con mascota,
 * propietario y veterinario.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Cita - CitaServiceImpl")
class CitaServiceImplTest {

    @Mock
    private CitaRepository citaRepository;
    @Mock
    private MascotaRepository mascotaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private CitaServiceImpl citaService;

    private Usuario propietario;
    private Usuario veterinario;
    private Mascota mascota;
    private LocalDateTime fechaFutura;

    @BeforeEach
    void setUp() {
        propietario = Usuario.builder().id(1L).email("cliente@petsalud.cl").nombre("Ana").rol(Rol.CLIENTE).build();
        veterinario = Usuario.builder().id(2L).email("vet@petsalud.cl").nombre("Carlos").rol(Rol.VETERINARIO).build();
        mascota = Mascota.builder().id(10L).nombre("Firulais").especie("Perro").propietario(propietario).build();
        fechaFutura = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
    }

    @Nested
    @DisplayName("Agendar cita")
    class AgendarCita {

        @Test
        @DisplayName("Reserva valida queda en estado 'Agendada' con mascota, propietario y veterinario asignados")
        void agendarCita_datosValidos_quedaAgendadaConRelaciones() {
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
            when(citaRepository.findByVeterinarioId(2L)).thenReturn(List.of());
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            Cita cita = citaService.agendarCita(10L, 2L, fechaFutura, "Control anual");

            assertAll(
                    () -> assertEquals("Agendada", cita.getEstado()),
                    () -> assertEquals(fechaFutura, cita.getFechaHora()),
                    () -> assertEquals("Control anual", cita.getMotivo()),
                    () -> assertSame(mascota, cita.getMascota()),
                    () -> assertSame(veterinario, cita.getVeterinario()),
                    () -> assertEquals(Rol.VETERINARIO, cita.getVeterinario().getRol()),
                    () -> assertNotNull(cita.getMascota().getPropietario(), "La mascota debe tener propietario registrado"),
                    () -> assertEquals(1L, cita.getMascota().getPropietario().getId())
            );
            verify(citaRepository).save(any(Cita.class));
        }

        @Test
        @DisplayName("Se permite agendar si el veterinario tiene otra cita en un horario distinto")
        void agendarCita_veterinarioConOtraHora_permiteAgendar() {
            Cita otra = Cita.builder().id(5L).fechaHora(fechaFutura.plusHours(1)).estado("Agendada").build();
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
            when(citaRepository.findByVeterinarioId(2L)).thenReturn(List.of(otra));
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            Cita cita = citaService.agendarCita(10L, 2L, fechaFutura, "Vacuna");

            assertEquals("Agendada", cita.getEstado());
        }

        @Test
        @DisplayName("Se permite reutilizar un horario cuya cita anterior fue cancelada")
        void agendarCita_horarioDeCitaCancelada_permiteAgendar() {
            Cita cancelada = Cita.builder().id(6L).fechaHora(fechaFutura).estado("Cancelada").build();
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
            when(citaRepository.findByVeterinarioId(2L)).thenReturn(List.of(cancelada));
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            Cita cita = citaService.agendarCita(10L, 2L, fechaFutura, "Vacuna");

            assertEquals("Agendada", cita.getEstado());
        }

        @Test
        @DisplayName("Rechaza una fecha y hora ya ocupada por el mismo veterinario")
        void agendarCita_horarioOcupado_lanzaExcepcionYNoGuarda() {
            Cita ocupada = Cita.builder().id(7L).fechaHora(fechaFutura).estado("Agendada").build();
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
            when(citaRepository.findByVeterinarioId(2L)).thenReturn(List.of(ocupada));

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 2L, fechaFutura, "Control"));

            assertTrue(ex.getMessage().toLowerCase().contains("horario"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza la cita si la mascota no existe")
        void agendarCita_mascotaInexistente_lanzaExcepcion() {
            when(mascotaRepository.findById(99L)).thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(99L, 2L, fechaFutura, "Control"));

            assertEquals("Mascota no encontrada", ex.getMessage());
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza la cita si la mascota no tiene propietario registrado")
        void agendarCita_mascotaSinPropietario_lanzaExcepcion() {
            Mascota sinDueno = Mascota.builder().id(11L).nombre("Michi").especie("Gato").build();
            when(mascotaRepository.findById(11L)).thenReturn(Optional.of(sinDueno));

            assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(11L, 2L, fechaFutura, "Control"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza la cita si el veterinario no existe")
        void agendarCita_veterinarioInexistente_lanzaExcepcion() {
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(88L)).thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 88L, fechaFutura, "Control"));

            assertEquals("Veterinario no encontrado", ex.getMessage());
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza asignar como veterinario a un usuario con rol CLIENTE")
        void agendarCita_usuarioNoVeterinario_lanzaExcepcion() {
            when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
            when(usuarioRepository.findById(1L)).thenReturn(Optional.of(propietario));

            assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 1L, fechaFutura, "Control"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza una cita sin fecha y hora")
        void agendarCita_fechaNula_lanzaExcepcion() {
            assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 2L, null, "Control"));
            verify(citaRepository, never()).save(any());
        }

        @Test
        @DisplayName("Rechaza una cita con fecha en el pasado")
        void agendarCita_fechaPasada_lanzaExcepcion() {
            assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 2L, LocalDateTime.now().minusDays(1), "Control"));
            verify(citaRepository, never()).save(any());
        }

        @ParameterizedTest(name = "motivo = \"{0}\"")
        @ValueSource(strings = {"", "   "})
        @DisplayName("Rechaza una cita sin motivo (campo vacio)")
        void agendarCita_motivoVacio_lanzaExcepcion(String motivo) {
            assertThrows(IllegalArgumentException.class,
                    () -> citaService.agendarCita(10L, 2L, fechaFutura, motivo));
            verify(citaRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Cambio de estado")
    class CambioEstado {

        @ParameterizedTest(name = "nuevo estado = {0}")
        @ValueSource(strings = {"Completada", "Cancelada", "Agendada"})
        @DisplayName("Actualiza la cita a un estado permitido")
        void actualizarEstado_estadoValido_actualiza(String nuevoEstado) {
            Cita cita = Cita.builder().id(1L).estado("Agendada").build();
            when(citaRepository.findById(1L)).thenReturn(Optional.of(cita));
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            Cita actualizada = citaService.actualizarEstadoCita(1L, nuevoEstado);

            assertEquals(nuevoEstado, actualizada.getEstado());
        }

        @Test
        @DisplayName("Rechaza un estado que no existe en el negocio")
        void actualizarEstado_estadoInvalido_lanzaExcepcion() {
            Cita cita = Cita.builder().id(1L).estado("Agendada").build();
            lenient().when(citaRepository.findById(1L)).thenReturn(Optional.of(cita));
            lenient().when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            assertThrows(IllegalArgumentException.class,
                    () -> citaService.actualizarEstadoCita(1L, "Perdida"));
            assertEquals("Agendada", cita.getEstado());
        }

        @Test
        @DisplayName("Lanza excepcion al actualizar una cita inexistente")
        void actualizarEstado_citaInexistente_lanzaExcepcion() {
            when(citaRepository.findById(50L)).thenReturn(Optional.empty());

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                    () -> citaService.actualizarEstadoCita(50L, "Completada"));
            assertEquals("Cita no encontrada", ex.getMessage());
        }

        @Test
        @DisplayName("Cancelar una cita cambia su estado a 'Cancelada' y conserva el registro")
        void cancelarCita_citaExistente_quedaCanceladaSinEliminarse() {
            Cita cita = Cita.builder().id(1L).estado("Agendada").build();
            when(citaRepository.findById(1L)).thenReturn(Optional.of(cita));
            when(citaRepository.save(any(Cita.class))).thenAnswer(inv -> inv.getArgument(0));

            citaService.cancelarCita(1L);

            ArgumentCaptor<Cita> captor = ArgumentCaptor.forClass(Cita.class);
            verify(citaRepository).save(captor.capture());
            assertEquals("Cancelada", captor.getValue().getEstado());
            verify(citaRepository, never()).deleteById(any());
        }

        @Test
        @DisplayName("Cancelar una cita inexistente lanza excepcion")
        void cancelarCita_citaInexistente_lanzaExcepcion() {
            when(citaRepository.findById(77L)).thenReturn(Optional.empty());

            assertThrows(IllegalArgumentException.class, () -> citaService.cancelarCita(77L));
            verify(citaRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("Consultas")
    class Consultas {

        @Test
        @DisplayName("Obtiene una cita por id")
        void obtenerCitaPorId_existente_retornaCita() {
            Cita cita = Cita.builder().id(1L).estado("Agendada").build();
            when(citaRepository.findById(1L)).thenReturn(Optional.of(cita));

            assertTrue(citaService.obtenerCitaPorId(1L).isPresent());
        }

        @Test
        @DisplayName("Lista las citas de una mascota")
        void listarCitasPorMascota_retornaCitasDeLaMascota() {
            Cita c1 = Cita.builder().id(1L).mascota(mascota).build();
            when(citaRepository.findByMascotaId(10L)).thenReturn(List.of(c1));

            List<Cita> citas = citaService.listarCitasPorMascota(10L);

            assertEquals(1, citas.size());
            assertEquals(10L, citas.get(0).getMascota().getId());
        }

        @Test
        @DisplayName("Lista las citas de un veterinario")
        void listarCitasPorVeterinario_retornaCitasDelVeterinario() {
            Cita c1 = Cita.builder().id(1L).veterinario(veterinario).build();
            Cita c2 = Cita.builder().id(2L).veterinario(veterinario).build();
            when(citaRepository.findByVeterinarioId(2L)).thenReturn(List.of(c1, c2));

            List<Cita> citas = citaService.listarCitasPorVeterinario(2L);

            assertEquals(2, citas.size());
            assertTrue(citas.stream().allMatch(c -> c.getVeterinario().getId().equals(2L)));
        }

        @Test
        @DisplayName("Lista las citas entre dos fechas")
        void listarCitasEntreFechas_retornaCitasDelRango() {
            LocalDateTime inicio = fechaFutura.minusHours(1);
            LocalDateTime fin = fechaFutura.plusHours(1);
            when(citaRepository.findByFechaHoraBetween(inicio, fin))
                    .thenReturn(List.of(Cita.builder().id(1L).fechaHora(fechaFutura).build()));

            assertEquals(1, citaService.listarCitasEntreFechas(inicio, fin).size());
        }
    }
}
