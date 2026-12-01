package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.entity.Rol;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de Usuario: datos validos (email, nombre, rol, contrasena),
 * roles CLIENTE / VETERINARIO / ADMIN y relacion cliente-mascotas.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Usuario - UsuarioServiceImpl")
class UsuarioServiceImplTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioServiceImpl usuarioService;

    private Usuario nuevoUsuario(String email, String nombre, Rol rol) {
        return Usuario.builder().email(email).nombre(nombre).password("Clave2024").rol(rol).build();
    }

    @ParameterizedTest(name = "rol = {0}")
    @EnumSource(Rol.class)
    @DisplayName("Registra un usuario valido para cada rol (CLIENTE, VETERINARIO, ADMIN)")
    void registrarUsuario_datosValidos_seGuardaConSuRol(Rol rol) {
        Usuario usuario = nuevoUsuario("persona@petsalud.cl", "Ana", rol);
        when(usuarioRepository.findByEmail("persona@petsalud.cl")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Clave2024")).thenReturn("$2a$10$hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario guardado = usuarioService.registrarUsuario(usuario);

        assertEquals(rol, guardado.getRol());
        assertEquals("persona@petsalud.cl", guardado.getEmail());
        assertEquals("Ana", guardado.getNombre());
    }

    @Test
    @DisplayName("La contrasena se guarda cifrada (BCrypt) y no en texto plano")
    void registrarUsuario_contrasenaSeGuardaCifrada() {
        Usuario usuario = nuevoUsuario("ana@petsalud.cl", "Ana", Rol.CLIENTE);
        when(usuarioRepository.findByEmail("ana@petsalud.cl")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Clave2024")).thenReturn("$2a$10$hash");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario guardado = usuarioService.registrarUsuario(usuario);

        assertNotEquals("Clave2024", guardado.getPassword());
        assertEquals("$2a$10$hash", guardado.getPassword());
    }

    @Test
    @DisplayName("Rechaza registrar un email que ya existe")
    void registrarUsuario_emailDuplicado_lanzaExcepcion() {
        Usuario usuario = nuevoUsuario("ana@petsalud.cl", "Ana", Rol.CLIENTE);
        when(usuarioRepository.findByEmail("ana@petsalud.cl")).thenReturn(Optional.of(usuario));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> usuarioService.registrarUsuario(usuario));

        assertEquals("El email ya está registrado", ex.getMessage());
        verify(usuarioRepository, never()).save(any());
    }

    @ParameterizedTest(name = "email = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "sin-arroba.cl", "ana@", "@petsalud.cl", "ana@petsalud", "ana petsalud@mail.cl"})
    @DisplayName("Rechaza emails vacios o con formato invalido")
    void registrarUsuario_emailInvalido_lanzaExcepcion(String email) {
        Usuario usuario = nuevoUsuario(email, "Ana", Rol.CLIENTE);
        lenient().when(usuarioRepository.findByEmail(any())).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrarUsuario(usuario));
        verify(usuarioRepository, never()).save(any());
    }

    @ParameterizedTest(name = "nombre = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Rechaza usuarios sin nombre")
    void registrarUsuario_nombreVacio_lanzaExcepcion(String nombre) {
        Usuario usuario = nuevoUsuario("ana@petsalud.cl", nombre, Rol.CLIENTE);
        lenient().when(usuarioRepository.findByEmail(any())).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrarUsuario(usuario));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Rechaza usuarios sin rol asignado")
    void registrarUsuario_rolNulo_lanzaExcepcion() {
        Usuario usuario = nuevoUsuario("ana@petsalud.cl", "Ana", null);
        lenient().when(usuarioRepository.findByEmail(any())).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrarUsuario(usuario));
        verify(usuarioRepository, never()).save(any());
    }

    @ParameterizedTest(name = "password = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"corta"})
    @DisplayName("Rechaza contrasenas vacias o de menos de 8 caracteres")
    void registrarUsuario_contrasenaInvalida_lanzaExcepcion(String password) {
        Usuario usuario = nuevoUsuario("ana@petsalud.cl", "Ana", Rol.CLIENTE);
        usuario.setPassword(password);
        lenient().when(usuarioRepository.findByEmail(any())).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> usuarioService.registrarUsuario(usuario));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un cliente puede tener varias mascotas asociadas")
    void cliente_conVariasMascotas_mantieneLaAsociacion() {
        Usuario cliente = nuevoUsuario("ana@petsalud.cl", "Ana", Rol.CLIENTE);
        cliente.setId(1L);
        Mascota m1 = Mascota.builder().id(10L).nombre("Firulais").especie("Perro").build();
        Mascota m2 = Mascota.builder().id(11L).nombre("Michi").especie("Gato").build();
        cliente.setMascotas(List.of(m1, m2));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cliente));

        Usuario encontrado = usuarioService.obtenerUsuarioPorId(1L).orElseThrow();

        assertEquals(Rol.CLIENTE, encontrado.getRol());
        assertEquals(2, encontrado.getMascotas().size());
    }

    @Test
    @DisplayName("Actualiza datos de contacto sin modificar email, contrasena ni rol")
    void actualizarUsuario_existente_actualizaSoloDatosPermitidos() {
        Usuario existente = Usuario.builder().id(1L).email("ana@petsalud.cl").password("hash")
                .nombre("Ana").rol(Rol.CLIENTE).build();
        Usuario cambios = Usuario.builder().email("otro@mail.cl").password("otra").rol(Rol.ADMIN)
                .nombre("Ana Maria").apellido("Rojas").telefono("+56911111111").direccion("Calama").build();
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(existente));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        Usuario actualizado = usuarioService.actualizarUsuario(1L, cambios);

        assertAll(
                () -> assertEquals("Ana Maria", actualizado.getNombre()),
                () -> assertEquals("Rojas", actualizado.getApellido()),
                () -> assertEquals("+56911111111", actualizado.getTelefono()),
                () -> assertEquals("Calama", actualizado.getDireccion()),
                () -> assertEquals("ana@petsalud.cl", actualizado.getEmail()),
                () -> assertEquals("hash", actualizado.getPassword()),
                () -> assertEquals(Rol.CLIENTE, actualizado.getRol())
        );
    }

    @Test
    @DisplayName("Actualizar un usuario inexistente lanza excepcion")
    void actualizarUsuario_inexistente_lanzaExcepcion() {
        when(usuarioRepository.findById(9L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> usuarioService.actualizarUsuario(9L, new Usuario()));
    }

    @Test
    @DisplayName("Busca un usuario por email")
    void obtenerUsuarioPorEmail_existente_retornaUsuario() {
        Usuario usuario = nuevoUsuario("ana@petsalud.cl", "Ana", Rol.CLIENTE);
        when(usuarioRepository.findByEmail("ana@petsalud.cl")).thenReturn(Optional.of(usuario));

        assertTrue(usuarioService.obtenerUsuarioPorEmail("ana@petsalud.cl").isPresent());
    }

    @Test
    @DisplayName("Elimina un usuario por id")
    void eliminarUsuario_invocaRepositorio() {
        usuarioService.eliminarUsuario(1L);
        verify(usuarioRepository).deleteById(1L);
    }

    @Test
    @DisplayName("Lista todos los usuarios")
    void listarUsuarios_retornaTodos() {
        when(usuarioRepository.findAll()).thenReturn(List.of(new Usuario(), new Usuario()));
        assertEquals(2, usuarioService.listarUsuarios().size());
    }
}
