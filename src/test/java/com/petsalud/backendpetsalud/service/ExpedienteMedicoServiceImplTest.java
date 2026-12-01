package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.ExpedienteMedicoRepository;
import com.petsalud.backendpetsalud.repository.MascotaRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de ExpedienteMedico: registros medicos completos (diagnostico y
 * tratamiento) y registro/acceso exclusivo por veterinarios.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ExpedienteMedico - ExpedienteMedicoServiceImpl")
class ExpedienteMedicoServiceImplTest {

    @Mock
    private ExpedienteMedicoRepository expedienteMedicoRepository;
    @Mock
    private MascotaRepository mascotaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private ExpedienteMedicoServiceImpl expedienteService;

    private Mascota mascota;
    private Usuario veterinario;

    @BeforeEach
    void setUp() {
        Usuario propietario = Usuario.builder().id(1L).email("ana@petsalud.cl").nombre("Ana").rol(Rol.CLIENTE).build();
        mascota = Mascota.builder().id(10L).nombre("Firulais").especie("Perro").propietario(propietario).build();
        veterinario = Usuario.builder().id(2L).email("vet@petsalud.cl").nombre("Carlos").rol(Rol.VETERINARIO).build();
    }

    private ExpedienteMedico registro(String diagnostico, String tratamiento) {
        return ExpedienteMedico.builder().descripcion("Consulta por decaimiento")
                .diagnostico(diagnostico).tratamiento(tratamiento).build();
    }

    @Test
    @DisplayName("Agrega un registro completo asociado a la mascota, al veterinario y con fecha")
    void agregarRegistro_completo_seGuardaConRelacionesYFecha() {
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));
        when(expedienteMedicoRepository.save(any(ExpedienteMedico.class))).thenAnswer(inv -> inv.getArgument(0));

        ExpedienteMedico guardado = expedienteService.agregarRegistro(10L, 2L, registro("Gastritis", "Dieta blanda 5 dias"));

        assertAll(
                () -> assertSame(mascota, guardado.getMascota()),
                () -> assertSame(veterinario, guardado.getVeterinario()),
                () -> assertNotNull(guardado.getFecha()),
                () -> assertEquals("Gastritis", guardado.getDiagnostico()),
                () -> assertEquals("Dieta blanda 5 dias", guardado.getTratamiento())
        );
    }

    @Test
    @DisplayName("Rechaza el registro si la mascota no existe")
    void agregarRegistro_mascotaInexistente_lanzaExcepcion() {
        when(mascotaRepository.findById(99L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(99L, 2L, registro("Gastritis", "Dieta")));
        assertEquals("Mascota no encontrada", ex.getMessage());
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rechaza el registro si el veterinario no existe")
    void agregarRegistro_veterinarioInexistente_lanzaExcepcion() {
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        when(usuarioRepository.findById(88L)).thenReturn(Optional.empty());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 88L, registro("Gastritis", "Dieta")));
        assertEquals("Veterinario no encontrado", ex.getMessage());
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Solo un VETERINARIO puede registrar en el expediente (un CLIENTE es rechazado)")
    void agregarRegistro_usuarioNoVeterinario_lanzaExcepcion() {
        Usuario cliente = Usuario.builder().id(1L).email("ana@petsalud.cl").nombre("Ana").rol(Rol.CLIENTE).build();
        when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));

        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 1L, registro("Gastritis", "Dieta")));
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @ParameterizedTest(name = "diagnostico = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("Rechaza un registro incompleto sin diagnostico")
    void agregarRegistro_sinDiagnostico_lanzaExcepcion(String diagnostico) {
        lenient().when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        lenient().when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));

        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 2L, registro(diagnostico, "Dieta")));
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @ParameterizedTest(name = "tratamiento = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("Rechaza un registro incompleto sin tratamiento")
    void agregarRegistro_sinTratamiento_lanzaExcepcion(String tratamiento) {
        lenient().when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        lenient().when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));

        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 2L, registro("Gastritis", tratamiento)));
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rechaza un registro nulo")
    void agregarRegistro_registroNulo_lanzaExcepcion() {
        lenient().when(mascotaRepository.findById(10L)).thenReturn(Optional.of(mascota));
        lenient().when(usuarioRepository.findById(2L)).thenReturn(Optional.of(veterinario));

        assertThrows(IllegalArgumentException.class,
                () -> expedienteService.agregarRegistro(10L, 2L, null));
        verify(expedienteMedicoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Lista el historial medico de una mascota")
    void listarRegistrosPorMascota_retornaHistorial() {
        ExpedienteMedico r1 = registro("Gastritis", "Dieta");
        r1.setMascota(mascota);
        ExpedienteMedico r2 = registro("Otitis", "Gotas");
        r2.setMascota(mascota);
        when(expedienteMedicoRepository.findByMascotaId(10L)).thenReturn(List.of(r1, r2));

        List<ExpedienteMedico> historial = expedienteService.listarRegistrosPorMascota(10L);

        assertEquals(2, historial.size());
        assertTrue(historial.stream().allMatch(r -> r.getMascota().getId().equals(10L)));
    }

    @Test
    @DisplayName("Obtiene un registro por id")
    void obtenerRegistroPorId_existente_retornaRegistro() {
        when(expedienteMedicoRepository.findById(1L)).thenReturn(Optional.of(registro("Gastritis", "Dieta")));
        assertTrue(expedienteService.obtenerRegistroPorId(1L).isPresent());
    }

    @Test
    @DisplayName("Elimina un registro por id")
    void eliminarRegistro_invocaRepositorio() {
        expedienteService.eliminarRegistro(1L);
        verify(expedienteMedicoRepository).deleteById(1L);
    }
}
