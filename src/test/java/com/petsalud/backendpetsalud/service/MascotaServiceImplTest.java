package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Cita;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de Mascota: asignacion a propietarios (clientes), validacion de
 * nombre y especie, y consistencia con citas.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Mascota - MascotaServiceImpl")
class MascotaServiceImplTest {

    @Mock
    private MascotaRepository mascotaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private MascotaServiceImpl mascotaService;

    private Usuario cliente;

    @BeforeEach
    void setUp() {
        cliente = Usuario.builder().id(1L).email("ana@petsalud.cl").nombre("Ana").rol(Rol.CLIENTE).build();
    }

    private Mascota mascota(String nombre, String especie) {
        return Mascota.builder().nombre(nombre).especie(especie).raza("Mestizo")
                .fechaNacimiento(LocalDate.of(2020, 5, 1)).sexo("M").build();
    }

    @Test
    @DisplayName("Registra una mascota y la asigna a su propietario cliente")
    void registrarMascota_propietarioCliente_asignaPropietario() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));
        when(mascotaRepository.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        Mascota guardada = mascotaService.registrarMascota(mascota("Firulais", "Perro"), 1L);

        assertSame(cliente, guardada.getPropietario());
        assertEquals("Firulais", guardada.getNombre());
        assertEquals("Perro", guardada.getEspecie());
    }

    @Test
    @DisplayName("Rechaza registrar una mascota si el propietario no existe")
    void registrarMascota_propietarioInexistente_lanzaExcepcion() {
        when(usuarioRepository.findById(5L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> mascotaService.registrarMascota(mascota("Firulais", "Perro"), 5L));

        assertEquals("Propietario no encontrado", ex.getMessage());
        verify(mascotaRepository, never()).save(any());
    }

    @ParameterizedTest(name = "rol del propietario = {0}")
    @EnumSource(value = Rol.class, names = {"VETERINARIO", "ADMIN"})
    @DisplayName("Rechaza asignar una mascota a un usuario que no es CLIENTE")
    void registrarMascota_propietarioNoCliente_lanzaExcepcion(Rol rol) {
        Usuario noCliente = Usuario.builder().id(2L).email("staff@petsalud.cl").nombre("Staff").rol(rol).build();
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(noCliente));

        assertThrows(IllegalArgumentException.class,
                () -> mascotaService.registrarMascota(mascota("Firulais", "Perro"), 2L));
        verify(mascotaRepository, never()).save(any());
    }

    @ParameterizedTest(name = "nombre = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("Rechaza mascotas sin nombre")
    void registrarMascota_nombreVacio_lanzaExcepcion(String nombre) {
        lenient().when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));

        assertThrows(IllegalArgumentException.class,
                () -> mascotaService.registrarMascota(mascota(nombre, "Perro"), 1L));
        verify(mascotaRepository, never()).save(any());
    }

    @ParameterizedTest(name = "especie = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("Rechaza mascotas sin especie")
    void registrarMascota_especieVacia_lanzaExcepcion(String especie) {
        lenient().when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));

        assertThrows(IllegalArgumentException.class,
                () -> mascotaService.registrarMascota(mascota("Firulais", especie), 1L));
        verify(mascotaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un propietario puede tener multiples mascotas")
    void listarMascotasPorPropietario_retornaTodasSusMascotas() {
        Mascota m1 = mascota("Firulais", "Perro");
        m1.setPropietario(cliente);
        Mascota m2 = mascota("Michi", "Gato");
        m2.setPropietario(cliente);
        when(mascotaRepository.findByPropietarioId(1L)).thenReturn(List.of(m1, m2));

        List<Mascota> mascotas = mascotaService.listarMascotasPorPropietario(1L);

        assertEquals(2, mascotas.size());
        assertTrue(mascotas.stream().allMatch(m -> m.getPropietario().getId().equals(1L)));
    }

    @Test
    @DisplayName("Las citas de la mascota quedan asociadas a ella misma (consistencia mascota-cita)")
    void mascota_conCitas_mantieneConsistencia() {
        Mascota m = mascota("Firulais", "Perro");
        m.setId(10L);
        m.setPropietario(cliente);
        Cita c = Cita.builder().id(1L).fechaHora(LocalDateTime.now().plusDays(1)).estado("Agendada").build();
        m.setCitas(List.of(c));
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(m));

        Mascota encontrada = mascotaService.obtenerMascotaPorId(10L).orElseThrow();

        assertEquals(1, encontrada.getCitas().size());
        assertEquals("Agendada", encontrada.getCitas().get(0).getEstado());
        assertEquals(Rol.CLIENTE, encontrada.getPropietario().getRol());
    }

    @Test
    @DisplayName("Actualiza los datos de la mascota existente")
    void actualizarMascota_existente_actualizaDatos() {
        Mascota existente = mascota("Firulais", "Perro");
        existente.setId(10L);
        Mascota cambios = mascota("Max", "Perro");
        cambios.setRaza("Labrador");
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(existente));
        when(mascotaRepository.save(any(Mascota.class))).thenAnswer(inv -> inv.getArgument(0));

        Mascota actualizada = mascotaService.actualizarMascota(10L, cambios);

        assertEquals("Max", actualizada.getNombre());
        assertEquals("Labrador", actualizada.getRaza());
    }

    @Test
    @DisplayName("Actualizar una mascota inexistente lanza excepcion")
    void actualizarMascota_inexistente_lanzaExcepcion() {
        when(mascotaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> mascotaService.actualizarMascota(99L, mascota("Max", "Perro")));
    }

    @Test
    @DisplayName("Elimina una mascota por id")
    void eliminarMascota_invocaRepositorio() {
        mascotaService.eliminarMascota(10L);
        verify(mascotaRepository).deleteById(10L);
    }
}
