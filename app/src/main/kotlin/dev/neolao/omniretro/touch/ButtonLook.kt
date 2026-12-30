package dev.neolao.omniretro.touch

private const val WHITE = 0xFFFFFFFFL
private const val DARK_INK = 0xFF14161CL

/** The fill of a button at rest and pressed, and the color of what is written on it, as `0xAARRGGBB`. */
enum class ButtonPaint(
    val fill: Long,
    val pressedFill: Long,
    val ink: Long,
) {
    Black(0xFF26282EL, 0xFF4F535FL, WHITE),
    Charcoal(0xFF4A4D55L, 0xFF6C707CL, WHITE),
    Slate(0xFF5A5D66L, 0xFF3C3F48L, WHITE),
    Grey(0xFF9A9DA6L, 0xFFC6C8D0L, DARK_INK),
    Light(0xFFD3D4DAL, 0xFF9FA2ADL, DARK_INK),
    Red(0xFFD62F2FL, 0xFF9C1F1FL, WHITE),
    Orange(0xFFF04A24L, 0xFFFF7A4DL, DARK_INK),
    Yellow(0xFFF2C21AL, 0xFFC99A0CL, DARK_INK),
    Gold(0xFFF7B500L, 0xFFC48A00L, DARK_INK),
    Green(0xFF1A8245L, 0xFF116030L, WHITE),
    Blue(0xFF2F62C9L, 0xFF1F449AL, WHITE),
    Burgundy(0xFFA3265FL, 0xFF751A44L, WHITE),
    Teal(0xFF3FBFAEL, 0xFF7FE0D2L, DARK_INK),
    Indigo(0xFF5A48B8L, 0xFF3E2F8AL, WHITE),

    /** The buttons that show a PlayStation symbol, and the combinations that show several. */
    Symbol(SYMBOL_FILL_COLOR, NEUTRAL_FILL_COLOR, WHITE),

    /** The menu button, the actions and the combinations. */
    Accent(0xFF6A3DE8L, 0xFF4A28B0L, WHITE),

    /** The face buttons of the New Nintendo 3DS: black, with a letter in color; pressed, as dark as black gets. */
    BlackWithRed(0xFF26282EL, 0xFF000000L, 0xFFFF6B6BL),
    BlackWithYellow(0xFF26282EL, 0xFF000000L, 0xFFFFD23FL),
    BlackWithBlue(0xFF26282EL, 0xFF000000L, 0xFF7FB2FFL),
    BlackWithGreen(0xFF26282EL, 0xFF000000L, 0xFF5FD48AL),
}

/** How a cross is drawn: four arms joined, four pointed arms apart, or four round buttons. */
enum class CrossForm {
    Plus,
    Split,
    Round,
}

/** What the drawing needs to know about a control, besides its shape. */
data class ControlLook(
    val paint: ButtonPaint,
    val cross: CrossForm = CrossForm.Plus,
    val disc: ButtonPaint? = null,
    val isSquare: Boolean = false,
    val isTriangle: Boolean = false,
    val label: String? = null,
)

/** The look of one console's pad: a paint per kind of control, the forms, and the controls that differ. */
data class PadLook(
    val round: ButtonPaint,
    val cross: ButtonPaint,
    val pill: ButtonPaint,
    val shoulder: ButtonPaint = pill,
    val knob: ButtonPaint = ButtonPaint.Black,
    val crossForm: CrossForm = CrossForm.Plus,
    val disc: ButtonPaint? = null,
    val squareButtons: Boolean = false,
    val triangleStart: Boolean = false,
    val rightStickLabel: String? = null,
    val overrides: Map<TouchControl, ButtonPaint> = emptyMap(),
)

private fun allOf(paint: ButtonPaint) = PadLook(paint, paint, paint)

private val NES = PadLook(ButtonPaint.Red, ButtonPaint.Black, ButtonPaint.Black)
private val PC_ENGINE = PadLook(ButtonPaint.Grey, ButtonPaint.Grey, ButtonPaint.Black, disc = ButtonPaint.Charcoal)
private val MASTER_SYSTEM =
    PadLook(ButtonPaint.Charcoal, ButtonPaint.Black, ButtonPaint.Black, disc = ButtonPaint.Black)
private val GAME_GEAR =
    PadLook(
        ButtonPaint.Black,
        ButtonPaint.Black,
        ButtonPaint.Black,
        disc = ButtonPaint.Charcoal,
        overrides = mapOf(TouchControl.Start to ButtonPaint.Blue),
    )
private val NEO_GEO_POCKET = allOf(ButtonPaint.Black).copy(disc = ButtonPaint.Charcoal)
private val ATARI_7800 = PadLook(ButtonPaint.Orange, ButtonPaint.Grey, ButtonPaint.Black, disc = ButtonPaint.Charcoal)
private val ATARI_2600 = PadLook(ButtonPaint.Orange, ButtonPaint.Black, ButtonPaint.Grey)
private val LYNX = allOf(ButtonPaint.Black).copy(squareButtons = true)
private val GAME_BOY = PadLook(ButtonPaint.Burgundy, ButtonPaint.Black, ButtonPaint.Grey)
private val GAME_BOY_ADVANCE = allOf(ButtonPaint.Light)
private val SUPER_NINTENDO =
    PadLook(
        ButtonPaint.Charcoal,
        ButtonPaint.Charcoal,
        ButtonPaint.Charcoal,
        shoulder = ButtonPaint.Grey,
        overrides =
            mapOf(
                TouchControl.A to ButtonPaint.Red,
                TouchControl.B to ButtonPaint.Yellow,
                TouchControl.X to ButtonPaint.Blue,
                TouchControl.Y to ButtonPaint.Green,
            ),
    )
private val NINTENDO_DS = allOf(ButtonPaint.Black)
private val NINTENDO_3DS =
    allOf(ButtonPaint.Black).copy(
        knob = ButtonPaint.Charcoal,
        rightStickLabel = "C",
        overrides =
            mapOf(
                TouchControl.A to ButtonPaint.BlackWithRed,
                TouchControl.B to ButtonPaint.BlackWithYellow,
                TouchControl.X to ButtonPaint.BlackWithBlue,
                TouchControl.Y to ButtonPaint.BlackWithGreen,
            ),
    )
private val MEGA_DRIVE =
    PadLook(
        ButtonPaint.Black,
        ButtonPaint.Black,
        ButtonPaint.Slate,
        disc = ButtonPaint.Charcoal,
        overrides =
            mapOf(
                TouchControl.RoundL to ButtonPaint.Slate,
                TouchControl.X to ButtonPaint.Slate,
                TouchControl.RoundR to ButtonPaint.Slate,
            ),
    )
private val PLAYSTATION =
    PadLook(
        ButtonPaint.Symbol,
        ButtonPaint.Black,
        ButtonPaint.Black,
        shoulder = ButtonPaint.Grey,
        crossForm = CrossForm.Split,
    )
private val PSP = PLAYSTATION.copy(shoulder = ButtonPaint.Black)
private val NINTENDO_64 =
    PadLook(
        ButtonPaint.Black,
        ButtonPaint.Charcoal,
        ButtonPaint.Black,
        shoulder = ButtonPaint.Grey,
        knob = ButtonPaint.Light,
        overrides =
            mapOf(
                TouchControl.B to ButtonPaint.Blue,
                TouchControl.Y to ButtonPaint.Green,
                TouchControl.Cpad to ButtonPaint.Gold,
                TouchControl.Start to ButtonPaint.Red,
            ),
    )
private val GAMECUBE =
    allOf(ButtonPaint.Light).copy(
        knob = ButtonPaint.Light,
        rightStickLabel = "C",
        overrides =
            mapOf(
                TouchControl.A to ButtonPaint.Teal,
                TouchControl.B to ButtonPaint.Red,
                TouchControl.RightStick to ButtonPaint.Gold,
                TouchControl.R to ButtonPaint.Indigo,
            ),
    )
private val DREAMCAST =
    allOf(ButtonPaint.Light).copy(
        knob = ButtonPaint.Light,
        triangleStart = true,
        overrides =
            mapOf(
                TouchControl.B to ButtonPaint.Red,
                TouchControl.A to ButtonPaint.Blue,
                TouchControl.Y to ButtonPaint.Yellow,
                TouchControl.X to ButtonPaint.Green,
            ),
    )
private val ARCADE =
    PadLook(
        ButtonPaint.Light,
        ButtonPaint.Black,
        ButtonPaint.Black,
        overrides =
            mapOf(
                TouchControl.B to ButtonPaint.Red,
                TouchControl.A to ButtonPaint.Yellow,
                TouchControl.Y to ButtonPaint.Green,
                TouchControl.X to ButtonPaint.Blue,
            ),
    )
private val WONDERSWAN = allOf(ButtonPaint.Light).copy(crossForm = CrossForm.Split)

private val PAD_LOOKS: Map<String, PadLook> =
    mapOf(
        "nes" to NES,
        "pce" to PC_ENGINE,
        "pcecd" to PC_ENGINE,
        "sms" to MASTER_SYSTEM,
        "gg" to GAME_GEAR,
        "ngp" to NEO_GEO_POCKET,
        "ngc" to NEO_GEO_POCKET,
        "atari7800" to ATARI_7800,
        "atari2600" to ATARI_2600,
        "lynx" to LYNX,
        "gb" to GAME_BOY,
        "gbc" to allOf(ButtonPaint.Black),
        "gba" to GAME_BOY_ADVANCE,
        "snes" to SUPER_NINTENDO,
        "nds" to NINTENDO_DS,
        "3ds" to NINTENDO_3DS,
        "md" to MEGA_DRIVE,
        "segacd" to MEGA_DRIVE,
        "psx" to PLAYSTATION,
        "ps2" to PLAYSTATION,
        "psp" to PSP,
        "n64" to NINTENDO_64,
        "gamecube" to GAMECUBE,
        "dreamcast" to DREAMCAST,
        "arcade" to ARCADE,
        verticalPadId("arcade") to ARCADE,
        "ws" to WONDERSWAN,
        "wsc" to WONDERSWAN,
        verticalPadId("ws") to WONDERSWAN,
        verticalPadId("wsc") to WONDERSWAN,
    ) + DS_PAD_IDS.associateWith { NINTENDO_DS } + THREE_DS_PAD_IDS.associateWith { NINTENDO_3DS }

/** The look of the pad [padId] (see [padOf]), or null for an id with no pad. */
internal fun padLookOf(padId: String): PadLook? = PAD_LOOKS[padId]

private val FACE_BUTTONS =
    setOf(
        TouchControl.A,
        TouchControl.B,
        TouchControl.X,
        TouchControl.Y,
        TouchControl.RoundL,
        TouchControl.RoundR,
    )

/** How [control] of the pad [padId] looks: the menu button, the actions and the combinations the accent violet. */
internal fun controlLook(
    padId: String,
    control: TouchControl,
): ControlLook {
    val look = padLookOf(padId)
    if (look == null || control !is TouchControl.Default) {
        return ControlLook(ButtonPaint.Accent)
    }
    val paint = look.overrides[control] ?: paintOfKind(look, control)
    var disc: ButtonPaint? = null
    if (control == TouchControl.Dpad) {
        disc = look.disc
    }
    var label: String? = null
    if (control == TouchControl.RightStick) {
        label = look.rightStickLabel
    }
    return ControlLook(
        paint = paint,
        cross = crossFormOf(look, control),
        disc = disc,
        isSquare = look.squareButtons && control in FACE_BUTTONS,
        isTriangle = look.triangleStart && control == TouchControl.Start,
        label = label,
    )
}

private fun paintOfKind(
    look: PadLook,
    control: TouchControl.Default,
): ButtonPaint =
    when (control) {
        TouchControl.Dpad, TouchControl.Ypad, TouchControl.Xpad, TouchControl.Cpad -> look.cross
        TouchControl.LeftStick, TouchControl.RightStick -> look.knob
        TouchControl.L, TouchControl.R, TouchControl.L2, TouchControl.R2 -> look.shoulder
        TouchControl.Start, TouchControl.Select -> look.pill
        else -> look.round
    }

private fun crossFormOf(
    look: PadLook,
    control: TouchControl.Default,
): CrossForm {
    if (control == TouchControl.Cpad) {
        return CrossForm.Round
    }
    return look.crossForm
}

private const val TRIANGLE_RISE = 1.3f

/** The height of a Start drawn as a triangle on a pill [pillHeight] tall: taller, but not past a touch area. */
fun triangleHeight(pillHeight: Float): Float = maxOf(pillHeight, minOf(TRIANGLE_RISE * pillHeight, MIN_HIT_SIZE))
