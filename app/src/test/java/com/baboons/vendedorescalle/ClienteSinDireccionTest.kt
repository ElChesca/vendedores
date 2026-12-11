package com.baboons.vendedorescalle

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class ClienteSinDireccionTest {
    @Test
    fun clienteConDireccionNullNoMuestraElTextoNull() {
        val parsed = SellerCustomer.fromJson(
            JSONObject("""{"id": 55489, "nombre": "AZUL CEDA", "direccion": null, "telefono": "+54 9 3544 68-0214"}""")
        )
        assertEquals("AZUL CEDA", parsed.name)
        assertEquals("", parsed.address)
        assertEquals("+54 9 3544 68-0214", parsed.phone)
    }

    @Test
    fun clienteSinCamposOConTelefonoNullQuedaVacio() {
        val parsed = SellerCustomer.fromJson(JSONObject("""{"id": 1, "nombre": null, "telefono": null}"""))
        assertEquals("", parsed.name)
        assertEquals("", parsed.address)
        assertEquals("", parsed.phone)
    }

    @Test
    fun clienteConDireccionConservaElTexto() {
        val parsed = SellerCustomer.fromJson(
            JSONObject("""{"id": 2, "nombre": "Norte", "direccion": "Mitre 1", "telefono": "2664000000"}""")
        )
        assertEquals("Mitre 1", parsed.address)
        assertEquals("2664000000", parsed.phone)
    }

    @Test
    fun elRecorridoNoHeredaNullDelCatalogo() {
        val catalogo = listOf(
            SellerCustomer.fromJson(JSONObject("""{"id": 5, "nombre": "Sur", "direccion": null, "telefono": null}"""))
        )
        val entry = PlanEntry.fromJson(
            JSONObject("""{"id": 1, "cliente_id": 5, "cliente_direccion": null, "cliente_telefono": null}""")
        )
        assertEquals("", entry.direccionVisible(catalogo))
        assertEquals("", entry.telefonoVisible(catalogo))
    }

    @Test
    fun pedidosYMensajesConNullQuedanVacios() {
        val order = SellerOrder.fromJson(
            JSONObject("""{"name": null, "fecha": null, "cliente": null, "state": null, "venta_id": 7}""")
        )
        assertEquals("", order.name)
        assertEquals("V-7", order.title)
        assertEquals("", order.fecha)
        assertEquals("", order.cliente)
        assertEquals("", order.state)
        val message = DailyMessage.fromJson(JSONObject("""{"id": 1, "titulo": null, "contenido": null}"""))
        assertEquals("", message.title)
        assertEquals("", message.content)
    }
}
