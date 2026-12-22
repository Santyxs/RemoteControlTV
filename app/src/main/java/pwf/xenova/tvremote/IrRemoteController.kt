package pwf.xenova.tvremote

import android.content.Context
import android.hardware.ConsumerIrManager

/**
 * Acciones soportadas por el mando universal.
 */
enum class RemoteAction {
    POWER, VOL_UP, VOL_DOWN, MUTE,
    CH_UP, CH_DOWN,
    UP, DOWN, LEFT, RIGHT, OK,
    MENU, EXIT, BACK, HOME, GUIDE, HDMI, INFO, CH_LIST, SOURCE,
    NUM_0, NUM_1, NUM_2, NUM_3, NUM_4, NUM_5, NUM_6, NUM_7, NUM_8, NUM_9
}

/**
 * Marcas soportadas. Cada una define su propio set de códigos NEC.
 * Los códigos aquí son ejemplos genéricos de protocolo NEC amplio uso;
 * en un mando real conviene permitir "aprendizaje" o ampliar esta tabla
 * con los códigos exactos del modelo del usuario.
 */
enum class TvBrand(val displayName: String) {
    SAMSUNG("Samsung"),
    LG("LG"),
    SONY("Sony"),
    PANASONIC("Panasonic"),
    TCL_HISENSE("Hisense"),
    PHILIPS("Philips"),
    XIAOMI("Xiaomi"),
    TOSHIBA("Toshiba"),
    GENERIC_NEC("Genérico (NEC)")
}

/**
 * Orden de marcas para el asistente de configuración: las que tienen perfil
 * propio primero, GENERIC_NEC al final como último recurso.
 */
val SETUP_BRAND_ORDER = listOf(
    TvBrand.SAMSUNG, TvBrand.LG, TvBrand.SONY, TvBrand.PANASONIC,
    TvBrand.TCL_HISENSE, TvBrand.PHILIPS, TvBrand.XIAOMI, TvBrand.TOSHIBA,
    TvBrand.GENERIC_NEC
)

/**
 * Resultado de intentar enviar una acción por IR.
 */
sealed class SendResult {
    object Success : SendResult()
    object NoHardware : SendResult()
    object NoCode : SendResult()
    data class Exception(val message: String) : SendResult()
}

/**
 * Envuelve ConsumerIrManager y traduce RemoteAction -> pulsos IR (protocolo NEC).
 */
class IrRemoteController(context: Context) {

    private val irManager: ConsumerIrManager? = try {
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
    } catch (e: Exception) {
        null
    }

    /** true si el hardware existe y está disponible en este teléfono.
     * Algunos ROMs (ej. MIUI/HyperOS en teléfonos sin emisor IR real) exponen
     * el servicio pero lanzan una excepción al consultarlo o usarlo — de ahí
     * el try/catch, para no tumbar la app en esos casos. */
    val isIrAvailable: Boolean
        get() = try {
            irManager?.hasIrEmitter() == true
        } catch (e: Exception) {
            false
        }

    private val prefs = context.applicationContext
        .getSharedPreferences("tvremote_prefs", Context.MODE_PRIVATE)

    /** Marca elegida. Se guarda para que no vuelva a Samsung al reabrir la app. */
    var brand: TvBrand = TvBrand.values()
        .firstOrNull { it.name == prefs.getString("tv_brand", null) } ?: TvBrand.SAMSUNG
        set(value) {
            field = value
            prefs.edit().putString("tv_brand", value.name).apply()
        }

    /** Frecuencia portadora típica NEC en Hz */
    private val carrierFrequency = 38000

    /**
     * Códigos NEC (address, command) por marca y acción.
     * Address/command genéricos; sustituir por los del mando real capturado
     * con una app "IR learner" si el control remoto original está disponible.
     */
    private val codeTable: Map<TvBrand, Map<RemoteAction, Pair<Int, Int>>> = mapOf(
        TvBrand.SAMSUNG to mapOf(
            RemoteAction.POWER to (0x07 to 0x02),
            RemoteAction.VOL_UP to (0x07 to 0x07),
            RemoteAction.VOL_DOWN to (0x07 to 0x0B),
            RemoteAction.MUTE to (0x07 to 0x0F),
            RemoteAction.CH_UP to (0x07 to 0x12),
            RemoteAction.CH_DOWN to (0x07 to 0x10),
            RemoteAction.UP to (0x07 to 0x60),
            RemoteAction.DOWN to (0x07 to 0x61),
            RemoteAction.LEFT to (0x07 to 0x65),
            RemoteAction.RIGHT to (0x07 to 0x62),
            RemoteAction.OK to (0x07 to 0x68),
            RemoteAction.MENU to (0x07 to 0x1A),
            RemoteAction.EXIT to (0x07 to 0x2D),
            RemoteAction.BACK to (0x07 to 0x58),
            RemoteAction.HOME to (0x07 to 0x79),
            RemoteAction.GUIDE to (0x07 to 0x4F),
            RemoteAction.HDMI to (0x07 to 0x22),
            RemoteAction.INFO to (0x07 to 0x1F),
            RemoteAction.CH_LIST to (0x07 to 0x6B),
            RemoteAction.SOURCE to (0x07 to 0x01),
            RemoteAction.NUM_1 to (0x07 to 0x04),
            RemoteAction.NUM_2 to (0x07 to 0x05),
            RemoteAction.NUM_3 to (0x07 to 0x06),
            RemoteAction.NUM_4 to (0x07 to 0x08),
            RemoteAction.NUM_5 to (0x07 to 0x09),
            RemoteAction.NUM_6 to (0x07 to 0x0A),
            RemoteAction.NUM_7 to (0x07 to 0x0C),
            RemoteAction.NUM_8 to (0x07 to 0x0D),
            RemoteAction.NUM_9 to (0x07 to 0x0E),
            RemoteAction.NUM_0 to (0x07 to 0x11)
        ),
        TvBrand.LG to mapOf(
            RemoteAction.POWER to (0x04 to 0x08),
            RemoteAction.VOL_UP to (0x04 to 0x02),
            RemoteAction.VOL_DOWN to (0x04 to 0x03),
            RemoteAction.MUTE to (0x04 to 0x09),
            RemoteAction.CH_UP to (0x04 to 0x00),
            RemoteAction.CH_DOWN to (0x04 to 0x01),
            RemoteAction.UP to (0x04 to 0x40),
            RemoteAction.DOWN to (0x04 to 0x41),
            RemoteAction.LEFT to (0x04 to 0x07),
            RemoteAction.RIGHT to (0x04 to 0x06),
            RemoteAction.OK to (0x04 to 0x44),
            RemoteAction.MENU to (0x04 to 0x43),
            RemoteAction.EXIT to (0x04 to 0x5A),
            RemoteAction.BACK to (0x04 to 0x28),
            RemoteAction.HOME to (0x04 to 0x7A),
            RemoteAction.GUIDE to (0x04 to 0xAA),
            RemoteAction.HDMI to (0x04 to 0x0B),
            RemoteAction.INFO to (0x04 to 0xAA),
            RemoteAction.CH_LIST to (0x04 to 0xF0),
            RemoteAction.SOURCE to (0x04 to 0x0B),
            RemoteAction.NUM_1 to (0x04 to 0x11),
            RemoteAction.NUM_2 to (0x04 to 0x12),
            RemoteAction.NUM_3 to (0x04 to 0x13),
            RemoteAction.NUM_4 to (0x04 to 0x14),
            RemoteAction.NUM_5 to (0x04 to 0x15),
            RemoteAction.NUM_6 to (0x04 to 0x16),
            RemoteAction.NUM_7 to (0x04 to 0x17),
            RemoteAction.NUM_8 to (0x04 to 0x18),
            RemoteAction.NUM_9 to (0x04 to 0x19),
            RemoteAction.NUM_0 to (0x04 to 0x10)
        ),
        TvBrand.SONY to mapOf(
            RemoteAction.POWER to (0x01 to 0x15),
            RemoteAction.VOL_UP to (0x01 to 0x12),
            RemoteAction.VOL_DOWN to (0x01 to 0x13),
            RemoteAction.MUTE to (0x01 to 0x14),
            RemoteAction.CH_UP to (0x01 to 0x10),
            RemoteAction.CH_DOWN to (0x01 to 0x11),
            RemoteAction.UP to (0x01 to 0x74),
            RemoteAction.DOWN to (0x01 to 0x75),
            RemoteAction.LEFT to (0x01 to 0x34),
            RemoteAction.RIGHT to (0x01 to 0x33),
            RemoteAction.OK to (0x01 to 0x65),
            RemoteAction.MENU to (0x01 to 0x3B),
            RemoteAction.EXIT to (0x01 to 0x51),
            RemoteAction.BACK to (0x01 to 0x50),
            RemoteAction.HOME to (0x01 to 0x60),
            RemoteAction.HDMI to (0x01 to 0x25),
            RemoteAction.INFO to (0x01 to 0x3A),
            RemoteAction.SOURCE to (0x01 to 0x25),
            RemoteAction.NUM_1 to (0x01 to 0x00),
            RemoteAction.NUM_2 to (0x01 to 0x01),
            RemoteAction.NUM_3 to (0x01 to 0x02),
            RemoteAction.NUM_4 to (0x01 to 0x03),
            RemoteAction.NUM_5 to (0x01 to 0x04),
            RemoteAction.NUM_6 to (0x01 to 0x05),
            RemoteAction.NUM_7 to (0x01 to 0x06),
            RemoteAction.NUM_8 to (0x01 to 0x07),
            RemoteAction.NUM_9 to (0x01 to 0x08),
            RemoteAction.NUM_0 to (0x01 to 0x09)
        ),
        TvBrand.GENERIC_NEC to mapOf(
            RemoteAction.POWER to (0x00 to 0x0C),
            RemoteAction.VOL_UP to (0x00 to 0x10),
            RemoteAction.VOL_DOWN to (0x00 to 0x11),
            RemoteAction.MUTE to (0x00 to 0x0D),
            RemoteAction.CH_UP to (0x00 to 0x20),
            RemoteAction.CH_DOWN to (0x00 to 0x21),
            RemoteAction.UP to (0x00 to 0x40),
            RemoteAction.DOWN to (0x00 to 0x41),
            RemoteAction.LEFT to (0x00 to 0x42),
            RemoteAction.RIGHT to (0x00 to 0x43),
            RemoteAction.OK to (0x00 to 0x44),
            RemoteAction.MENU to (0x00 to 0x45),
            RemoteAction.EXIT to (0x00 to 0x46),
            RemoteAction.BACK to (0x00 to 0x47),
            RemoteAction.HOME to (0x00 to 0x48),
            RemoteAction.GUIDE to (0x00 to 0x49),
            RemoteAction.HDMI to (0x00 to 0x4A),
            RemoteAction.INFO to (0x00 to 0x4B),
            RemoteAction.CH_LIST to (0x00 to 0x4C),
            RemoteAction.SOURCE to (0x00 to 0x4A),
            RemoteAction.NUM_1 to (0x00 to 0x01),
            RemoteAction.NUM_2 to (0x00 to 0x02),
            RemoteAction.NUM_3 to (0x00 to 0x03),
            RemoteAction.NUM_4 to (0x00 to 0x04),
            RemoteAction.NUM_5 to (0x00 to 0x05),
            RemoteAction.NUM_6 to (0x00 to 0x06),
            RemoteAction.NUM_7 to (0x00 to 0x07),
            RemoteAction.NUM_8 to (0x00 to 0x08),
            RemoteAction.NUM_9 to (0x00 to 0x09),
            RemoteAction.NUM_0 to (0x00 to 0x0A)
        ),
        TvBrand.PANASONIC to mapOf(
            RemoteAction.POWER to (0x40 to 0x3D),
            RemoteAction.VOL_UP to (0x40 to 0x20),
            RemoteAction.VOL_DOWN to (0x40 to 0x21),
            RemoteAction.MUTE to (0x40 to 0x22),
            RemoteAction.CH_UP to (0x40 to 0x24),
            RemoteAction.CH_DOWN to (0x40 to 0x25),
            RemoteAction.UP to (0x40 to 0x2C),
            RemoteAction.DOWN to (0x40 to 0x2D),
            RemoteAction.LEFT to (0x40 to 0x2E),
            RemoteAction.RIGHT to (0x40 to 0x2F),
            RemoteAction.OK to (0x40 to 0x30),
            RemoteAction.MENU to (0x40 to 0x06),
            RemoteAction.EXIT to (0x40 to 0x64),
            RemoteAction.BACK to (0x40 to 0x37),
            RemoteAction.HOME to (0x40 to 0x60),
            RemoteAction.GUIDE to (0x40 to 0x6A),
            RemoteAction.HDMI to (0x40 to 0x50),
            RemoteAction.INFO to (0x40 to 0x38),
            RemoteAction.CH_LIST to (0x40 to 0x1A),
            RemoteAction.SOURCE to (0x40 to 0x50),
            RemoteAction.NUM_1 to (0x40 to 0x01),
            RemoteAction.NUM_2 to (0x40 to 0x02),
            RemoteAction.NUM_3 to (0x40 to 0x03),
            RemoteAction.NUM_4 to (0x40 to 0x04),
            RemoteAction.NUM_5 to (0x40 to 0x05),
            RemoteAction.NUM_6 to (0x40 to 0x06),
            RemoteAction.NUM_7 to (0x40 to 0x07),
            RemoteAction.NUM_8 to (0x40 to 0x08),
            RemoteAction.NUM_9 to (0x40 to 0x09),
            RemoteAction.NUM_0 to (0x40 to 0x00)
        ),
        TvBrand.TCL_HISENSE to mapOf(
            RemoteAction.POWER to (0x00 to 0x0C),
            RemoteAction.VOL_UP to (0x00 to 0x1A),
            RemoteAction.VOL_DOWN to (0x00 to 0x1E),
            RemoteAction.MUTE to (0x00 to 0x0F),
            RemoteAction.CH_UP to (0x00 to 0x12),
            RemoteAction.CH_DOWN to (0x00 to 0x13),
            RemoteAction.UP to (0x00 to 0x50),
            RemoteAction.DOWN to (0x00 to 0x51),
            RemoteAction.LEFT to (0x00 to 0x52),
            RemoteAction.RIGHT to (0x00 to 0x53),
            RemoteAction.OK to (0x00 to 0x54),
            RemoteAction.MENU to (0x00 to 0x0E),
            RemoteAction.EXIT to (0x00 to 0x14),
            RemoteAction.BACK to (0x00 to 0x1D),
            RemoteAction.HOME to (0x00 to 0x58),
            RemoteAction.GUIDE to (0x00 to 0x59),
            RemoteAction.HDMI to (0x00 to 0x1B),
            RemoteAction.INFO to (0x00 to 0x5A),
            RemoteAction.CH_LIST to (0x00 to 0x5B),
            RemoteAction.SOURCE to (0x00 to 0x1B),
            RemoteAction.NUM_1 to (0x00 to 0x00),
            RemoteAction.NUM_2 to (0x00 to 0x01),
            RemoteAction.NUM_3 to (0x00 to 0x02),
            RemoteAction.NUM_4 to (0x00 to 0x03),
            RemoteAction.NUM_5 to (0x00 to 0x04),
            RemoteAction.NUM_6 to (0x00 to 0x05),
            RemoteAction.NUM_7 to (0x00 to 0x06),
            RemoteAction.NUM_8 to (0x00 to 0x07),
            RemoteAction.NUM_9 to (0x00 to 0x08),
            RemoteAction.NUM_0 to (0x00 to 0x09)
        ),
        TvBrand.PHILIPS to mapOf(
            RemoteAction.POWER to (0x80 to 0x0C),
            RemoteAction.VOL_UP to (0x80 to 0x10),
            RemoteAction.VOL_DOWN to (0x80 to 0x11),
            RemoteAction.MUTE to (0x80 to 0x0D),
            RemoteAction.CH_UP to (0x80 to 0x20),
            RemoteAction.CH_DOWN to (0x80 to 0x21),
            RemoteAction.UP to (0x80 to 0x40),
            RemoteAction.DOWN to (0x80 to 0x41),
            RemoteAction.LEFT to (0x80 to 0x42),
            RemoteAction.RIGHT to (0x80 to 0x43),
            RemoteAction.OK to (0x80 to 0x44),
            RemoteAction.MENU to (0x80 to 0x45),
            RemoteAction.EXIT to (0x80 to 0x46),
            RemoteAction.BACK to (0x80 to 0x47),
            RemoteAction.HOME to (0x80 to 0x48),
            RemoteAction.GUIDE to (0x80 to 0x49),
            RemoteAction.HDMI to (0x80 to 0x4A),
            RemoteAction.INFO to (0x80 to 0x4B),
            RemoteAction.CH_LIST to (0x80 to 0x4C),
            RemoteAction.SOURCE to (0x80 to 0x4A),
            RemoteAction.NUM_1 to (0x80 to 0x01),
            RemoteAction.NUM_2 to (0x80 to 0x02),
            RemoteAction.NUM_3 to (0x80 to 0x03),
            RemoteAction.NUM_4 to (0x80 to 0x04),
            RemoteAction.NUM_5 to (0x80 to 0x05),
            RemoteAction.NUM_6 to (0x80 to 0x06),
            RemoteAction.NUM_7 to (0x80 to 0x07),
            RemoteAction.NUM_8 to (0x80 to 0x08),
            RemoteAction.NUM_9 to (0x80 to 0x09),
            RemoteAction.NUM_0 to (0x80 to 0x0A)
        ),
        TvBrand.XIAOMI to mapOf(
            RemoteAction.POWER to (0x08 to 0x0C),
            RemoteAction.VOL_UP to (0x08 to 0x10),
            RemoteAction.VOL_DOWN to (0x08 to 0x11),
            RemoteAction.MUTE to (0x08 to 0x0D),
            RemoteAction.CH_UP to (0x08 to 0x20),
            RemoteAction.CH_DOWN to (0x08 to 0x21),
            RemoteAction.UP to (0x08 to 0x40),
            RemoteAction.DOWN to (0x08 to 0x41),
            RemoteAction.LEFT to (0x08 to 0x42),
            RemoteAction.RIGHT to (0x08 to 0x43),
            RemoteAction.OK to (0x08 to 0x44),
            RemoteAction.MENU to (0x08 to 0x45),
            RemoteAction.EXIT to (0x08 to 0x46),
            RemoteAction.BACK to (0x08 to 0x47),
            RemoteAction.HOME to (0x08 to 0x48),
            RemoteAction.GUIDE to (0x08 to 0x49),
            RemoteAction.HDMI to (0x08 to 0x4A),
            RemoteAction.INFO to (0x08 to 0x4B),
            RemoteAction.CH_LIST to (0x08 to 0x4C),
            RemoteAction.SOURCE to (0x08 to 0x4A),
            RemoteAction.NUM_1 to (0x08 to 0x01),
            RemoteAction.NUM_2 to (0x08 to 0x02),
            RemoteAction.NUM_3 to (0x08 to 0x03),
            RemoteAction.NUM_4 to (0x08 to 0x04),
            RemoteAction.NUM_5 to (0x08 to 0x05),
            RemoteAction.NUM_6 to (0x08 to 0x06),
            RemoteAction.NUM_7 to (0x08 to 0x07),
            RemoteAction.NUM_8 to (0x08 to 0x08),
            RemoteAction.NUM_9 to (0x08 to 0x09),
            RemoteAction.NUM_0 to (0x08 to 0x0A)
        ),
        TvBrand.TOSHIBA to mapOf(
            RemoteAction.POWER to (0x43 to 0x0C),
            RemoteAction.VOL_UP to (0x43 to 0x10),
            RemoteAction.VOL_DOWN to (0x43 to 0x11),
            RemoteAction.MUTE to (0x43 to 0x0D),
            RemoteAction.CH_UP to (0x43 to 0x20),
            RemoteAction.CH_DOWN to (0x43 to 0x21),
            RemoteAction.UP to (0x43 to 0x40),
            RemoteAction.DOWN to (0x43 to 0x41),
            RemoteAction.LEFT to (0x43 to 0x42),
            RemoteAction.RIGHT to (0x43 to 0x43),
            RemoteAction.OK to (0x43 to 0x44),
            RemoteAction.MENU to (0x43 to 0x45),
            RemoteAction.EXIT to (0x43 to 0x46),
            RemoteAction.BACK to (0x43 to 0x47),
            RemoteAction.HOME to (0x43 to 0x48),
            RemoteAction.GUIDE to (0x43 to 0x49),
            RemoteAction.HDMI to (0x43 to 0x4A),
            RemoteAction.INFO to (0x43 to 0x4B),
            RemoteAction.CH_LIST to (0x43 to 0x4C),
            RemoteAction.SOURCE to (0x43 to 0x4A),
            RemoteAction.NUM_1 to (0x43 to 0x01),
            RemoteAction.NUM_2 to (0x43 to 0x02),
            RemoteAction.NUM_3 to (0x43 to 0x03),
            RemoteAction.NUM_4 to (0x43 to 0x04),
            RemoteAction.NUM_5 to (0x43 to 0x05),
            RemoteAction.NUM_6 to (0x43 to 0x06),
            RemoteAction.NUM_7 to (0x43 to 0x07),
            RemoteAction.NUM_8 to (0x43 to 0x08),
            RemoteAction.NUM_9 to (0x43 to 0x09),
            RemoteAction.NUM_0 to (0x43 to 0x0A)
        )
    )

    /**
     * Envía una acción por IR. Devuelve un resultado que distingue "no hay
     * hardware", "no hay código para esta acción" y "el ROM lanzó una excepción
     * al transmitir" — para poder diagnosticar en vez de tragarse el error.
     */
    fun send(action: RemoteAction): SendResult {
        val manager = irManager ?: return SendResult.NoHardware
        val hasEmitter = try {
            manager.hasIrEmitter()
        } catch (e: Exception) {
            return SendResult.Exception(e.javaClass.simpleName + ": " + (e.message ?: "sin mensaje"))
        }
        if (!hasEmitter) return SendResult.NoHardware

        // Sony no usa NEC, así que un código genérico NEC no le serviría.
        val pair = codeTable[brand]?.get(action)
            ?: codeTable[TvBrand.GENERIC_NEC]?.get(action)?.takeIf { brand != TvBrand.SONY }
            ?: return SendResult.NoCode

        return try {
            when (brand) {
                TvBrand.SONY -> manager.transmit(40000, buildSonyPattern(pair.first, pair.second))
                TvBrand.SAMSUNG ->
                    manager.transmit(carrierFrequency, buildSamsungPattern(pair.first, pair.second))
                else -> manager.transmit(carrierFrequency, buildNecPattern(pair.first, pair.second))
            }
            SendResult.Success
        } catch (e: Exception) {
            SendResult.Exception(e.javaClass.simpleName + ": " + (e.message ?: "sin mensaje"))
        }
    }

    /**
     * Construye el patrón de pulsos (microsegundos) del protocolo real de Samsung
     * ("Samsung32"): header 4.5ms mark + 4.5ms space, 8 bits de dirección
     * repetidos TAL CUAL (sin invertir — a diferencia de NEC estándar), 8 bits
     * de comando + su inverso, y un stop bit final. Confirmado contra la
     * especificación IRP de Samsung32: (8,-8, D:8, S:8, F:8, ~F:8, stop).
     * Timing de bits idéntico a NEC (562us unidad).
     */
    private fun buildSamsungPattern(address: Int, command: Int): IntArray {
        val pulses = mutableListOf<Int>()
        val unit = 562

        // Header
        pulses.add(unit * 8) // 4.5ms mark
        pulses.add(unit * 8) // 4.5ms space

        fun addByte(byte: Int) {
            for (i in 0 until 8) {
                val bit = (byte shr i) and 1
                pulses.add(unit)
                pulses.add(if (bit == 1) unit * 3 else unit)
            }
        }

        val commandInv = command.inv() and 0xFF

        addByte(address and 0xFF)
        addByte(address and 0xFF) // repetido, NO invertido (a diferencia de NEC)
        addByte(command and 0xFF)
        addByte(commandInv)

        // Stop bit
        pulses.add(unit)

        return pulses.toIntArray()
    }

    /**
     * Construye el patrón de pulsos (microsegundos) de una trama NEC estándar:
     * header 9ms mark + 4.5ms space, 8 bits address (+ inverso), 8 bits command
     * (+ inverso), cada bit 562us mark + 562/1687us space, y un stop bit final.
     */
    private fun buildNecPattern(address: Int, command: Int): IntArray {
        val pulses = mutableListOf<Int>()
        val unit = 562

        // Header
        pulses.add(unit * 16) // 9ms mark
        pulses.add(unit * 8)  // 4.5ms space

        fun addByte(byte: Int) {
            for (i in 0 until 8) {
                val bit = (byte shr i) and 1
                pulses.add(unit)
                pulses.add(if (bit == 1) unit * 3 else unit)
            }
        }

        val addressInv = address.inv() and 0xFF
        val commandInv = command.inv() and 0xFF

        addByte(address and 0xFF)
        addByte(addressInv)
        addByte(command and 0xFF)
        addByte(commandInv)

        // Stop bit
        pulses.add(unit)

        return pulses.toIntArray()
    }

    /**
     * Sony SIRC de 12 bits: cabecera 2400/600 us, 7 bits de comando y 5 de
     * dirección (menos significativo primero), a 40 kHz. El televisor espera
     * la trama al menos tres veces, una cada 45 ms.
     */
    private fun buildSonyPattern(address: Int, command: Int): IntArray {
        val data = (command and 0x7F) or ((address and 0x1F) shl 7)
        val frame = mutableListOf(2400, 600)
        for (i in 0 until 12) {
            frame.add(if ((data shr i) and 1 == 1) 1200 else 600)
            frame.add(600)
        }
        // El último espacio se alarga hasta completar los 45 ms de la trama.
        frame[frame.lastIndex] += 45000 - frame.sum()
        return (frame + frame + frame).toIntArray()
    }
}
