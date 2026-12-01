package com.petsalud.backendpetsalud.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas de las relaciones bidireccionales entre entidades (Usuario-Mascota-Cita-ExpedienteMedico).
 * Verifican que la navegacion en ambos sentidos sea consistente y que los metodos generados
 * (toString / hashCode) no entren en recursion infinita cuando ambas partes se referencian.
 */
@DisplayName("Relaciones entre entidades")
class RelacionesEntidadesTest {

    private Usuario cliente() {
        return Usuario.builder().id(1L).email("ana@petsalud.cl").nombre("Ana").rol(Rol.CLIENTE)
                .mascotas(new ArrayList<>()).build();
    }

    @Test
    @DisplayName("Cliente con varias mascotas: la relacion es navegable en ambos sentidos")
    void clienteYMascotas_relacionBidireccionalConsistente() {
        Usuario cliente = cliente();
        Mascota perro = Mascota.builder().id(10L).nombre("Firulais").especie("Perro").propietario(cliente).build();
        Mascota gato = Mascota.builder().id(11L).nombre("Michi").especie("Gato").propietario(cliente).build();
        cliente.getMascotas().add(perro);
        cliente.getMascotas().add(gato);

        assertEquals(2, cliente.getMascotas().size());
        assertTrue(cliente.getMascotas().stream().allMatch(m -> m.getPropietario() == cliente));
    }

    @Test
    @DisplayName("Usuario y Mascota que se referencian mutuamente no provocan StackOverflowError")
    void usuarioMascota_toStringYHashCode_sinRecursionInfinita() {
        Usuario cliente = cliente();
        Mascota perro = Mascota.builder().id(10L).nombre("Firulais").especie("Perro").propietario(cliente).build();
        cliente.getMascotas().add(perro);

        assertDoesNotThrow(() -> cliente.toString());
        assertDoesNotThrow(() -> perro.toString());
        assertDoesNotThrow(() -> cliente.hashCode());
        assertDoesNotThrow(() -> perro.hashCode());
    }

    @Test
    @DisplayName("Mascota y sus Citas/Expedientes se referencian mutuamente sin recursion infinita")
    void mascotaCitaExpediente_sinRecursionInfinita() {
        Usuario vet = Usuario.builder().id(2L).email("vet@petsalud.cl").nombre("Carlos").rol(Rol.VETERINARIO).build();
        Mascota perro = Mascota.builder().id(10L).nombre("Firulais").especie("Perro").propietario(cliente())
                .citas(new ArrayList<>()).expedientesMedicos(new ArrayList<>()).build();
        Cita cita = Cita.builder().id(1L).fechaHora(LocalDateTime.now().plusDays(1)).estado("Agendada")
                .mascota(perro).veterinario(vet).build();
        ExpedienteMedico registro = ExpedienteMedico.builder().id(1L).diagnostico("Otitis").tratamiento("Gotas")
                .mascota(perro).veterinario(vet).build();
        perro.getCitas().add(cita);
        perro.getExpedientesMedicos().add(registro);

        assertSame(perro, perro.getCitas().get(0).getMascota());
        assertSame(perro, perro.getExpedientesMedicos().get(0).getMascota());
        assertDoesNotThrow(() -> perro.hashCode());
        assertDoesNotThrow(() -> cita.toString());
        assertDoesNotThrow(() -> registro.hashCode());
    }

    @Test
    @DisplayName("Una venta queda asociada a un cliente y a sus productos")
    void venta_asociadaAClienteYProductos() {
        Usuario cliente = cliente();
        Producto p = Producto.builder().id(1L).nombre("Collar").stock(3).build();
        Venta venta = Venta.builder().id(1L).usuario(cliente).productos(List.of(p)).build();

        assertSame(cliente, venta.getUsuario());
        assertEquals("Collar", venta.getProductos().get(0).getNombre());
    }
}
