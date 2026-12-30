package dev.neolao.omniretro.touch

internal const val ACTION_DIAMETER = 48f

/** The button each arm of the Y pad presses, by the direction of the arm. */
val YPAD_BUTTONS: Map<PadButton, PadButton> =
    mapOf(
        PadButton.Up to PadButton.R2,
        PadButton.Right to PadButton.R,
        PadButton.Down to PadButton.L2,
        PadButton.Left to PadButton.L,
    )

/** The button each arm of the X pad presses, by the direction of the arm. */
val XPAD_BUTTONS: Map<PadButton, PadButton> =
    mapOf(
        PadButton.Up to PadButton.Y,
        PadButton.Right to PadButton.X,
        PadButton.Down to PadButton.A,
        PadButton.Left to PadButton.B,
    )

/** The right stick direction each arm of the C cross presses, by the direction of the arm. */
val CPAD_BUTTONS: Map<PadButton, PadButton> =
    mapOf(
        PadButton.Up to PadButton.RightStickUp,
        PadButton.Right to PadButton.RightStickRight,
        PadButton.Down to PadButton.RightStickDown,
        PadButton.Left to PadButton.RightStickLeft,
    )

/** The game buttons a combination can press, over every console: the face and shoulder buttons and the pills, never the D-pad. */
val COMBO_BUTTONS: Set<PadButton> =
    setOf(
        PadButton.A,
        PadButton.B,
        PadButton.X,
        PadButton.Y,
        PadButton.L,
        PadButton.R,
        PadButton.L2,
        PadButton.R2,
        PadButton.Start,
        PadButton.Select,
    )

/** The outline a control is drawn and touched with. */
enum class Outline {
    Round,
    Rectangle,
    KidneyRight,
    KidneyUp,
}

/**
 * A touch control with its nominal size in dp (scale 1): [width] by [height], or a diameter for a round control.
 * It is one of the [Default] controls of its console's pad (see [padOf]), or a button the player added: a [Combo] or an [Action].
 * [buttons] are the pad buttons it presses: none for the D-pad, which presses directions, and for an action.
 */
sealed class TouchControl(
    val outline: Outline,
    val width: Float,
    val height: Float,
) {
    abstract val name: String
    abstract val buttons: Set<PadButton>

    /** One of the controls every layout starts with. */
    sealed class Default(
        override val name: String,
        override val buttons: Set<PadButton>,
        outline: Outline,
        width: Float,
        height: Float,
    ) : TouchControl(outline, width, height)

    data object Dpad : Default("Dpad", emptySet(), Outline.Round, DPAD_SIZE, DPAD_SIZE)

    data object A : Default("A", setOf(PadButton.A), Outline.Round, AB_DIAMETER, AB_DIAMETER)

    data object B : Default("B", setOf(PadButton.B), Outline.Round, AB_DIAMETER, AB_DIAMETER)

    data object X : Default("X", setOf(PadButton.X), Outline.Round, AB_DIAMETER, AB_DIAMETER)

    data object Y : Default("Y", setOf(PadButton.Y), Outline.Round, AB_DIAMETER, AB_DIAMETER)

    /** The X of the GameCube, a band bulging to the right: stored layouts name it "X" as they named the round one. */
    data object KidneyX : Default(
        "X",
        setOf(PadButton.X),
        Outline.KidneyRight,
        nominalKidney(Bulge.Right).width,
        nominalKidney(Bulge.Right).height,
    )

    /** The Y of the GameCube, a band bulging up. */
    data object KidneyY : Default(
        "Y",
        setOf(PadButton.Y),
        Outline.KidneyUp,
        nominalKidney(Bulge.Up).width,
        nominalKidney(Bulge.Up).height,
    )

    data object L : Default("L", setOf(PadButton.L), Outline.Rectangle, SHOULDER_WIDTH, SHOULDER_HEIGHT)

    data object R : Default("R", setOf(PadButton.R), Outline.Rectangle, SHOULDER_WIDTH, SHOULDER_HEIGHT)

    data object L2 : Default("L2", setOf(PadButton.L2), Outline.Rectangle, SHOULDER_WIDTH, SHOULDER_HEIGHT)

    data object R2 : Default("R2", setOf(PadButton.R2), Outline.Rectangle, SHOULDER_WIDTH, SHOULDER_HEIGHT)

    /** The second cross of the WonderSwan: Up presses R2, Right R, Down L2 and Left L. */
    data object Ypad : Default("Ypad", YPAD_BUTTONS.values.toSet(), Outline.Round, YPAD_SIZE, YPAD_SIZE)

    /** The analog stick every analog console has: it centres where the finger lands (see [nextSticks]). */
    data object LeftStick : Default("LeftStick", emptySet(), Outline.Round, DPAD_SIZE, DPAD_SIZE)

    /** The second analog stick of the PlayStation. */
    data object RightStick : Default("RightStick", emptySet(), Outline.Round, DPAD_SIZE, DPAD_SIZE)

    /** The C buttons of the Nintendo 64: each arm pushes the right stick that way, as the core reads it. */
    data object Cpad : Default("Cpad", CPAD_BUTTONS.values.toSet(), Outline.Round, YPAD_SIZE, YPAD_SIZE)

    /** The second cross of the WonderSwan held vertically: Up presses Y, Right X, Down A and Left B. */
    data object Xpad : Default("Xpad", XPAD_BUTTONS.values.toSet(), Outline.Round, YPAD_SIZE, YPAD_SIZE)

    /** A round button pressing the RetroPad L: the A button of the WonderSwan held vertically, the X of the Mega Drive, the 5 of the arcade. */
    data object RoundL : Default("RoundL", setOf(PadButton.L), Outline.Round, AB_DIAMETER, AB_DIAMETER)

    /** A round button pressing the RetroPad R: the B button of the WonderSwan held vertically, the Z of the Mega Drive, the 6 of the arcade. */
    data object RoundR : Default("RoundR", setOf(PadButton.R), Outline.Round, AB_DIAMETER, AB_DIAMETER)

    data object Start : Default("Start", setOf(PadButton.Start), Outline.Rectangle, PILL_WIDTH, PILL_HEIGHT)

    data object Select : Default("Select", setOf(PadButton.Select), Outline.Rectangle, PILL_WIDTH, PILL_HEIGHT)

    /** A round button pressing two or more [buttons] at once; [id] tells it from the others of its layout. */
    data class Combo(
        val id: Int,
        override val buttons: Set<PadButton>,
    ) : TouchControl(Outline.Round, AB_DIAMETER, AB_DIAMETER) {
        init {
            require(
                buttons.size >= 2 && COMBO_BUTTONS.containsAll(buttons),
            ) { "A combo needs 2 or more of $COMBO_BUTTONS" }
        }

        override val name: String get() = buttons.sorted().joinToString("+")
    }

    /** A small round button triggering an app [action]; [id] tells it from the others of its layout. */
    data class Action(
        val id: Int,
        val action: TouchAction,
    ) : TouchControl(Outline.Round, ACTION_DIAMETER, ACTION_DIAMETER) {
        override val name: String get() = action.name
        override val buttons: Set<PadButton> get() = emptySet()
    }
}

/** The button each arm of this control presses by the direction of the arm, when it is a second cross or the C cross; else null. */
fun TouchControl.crossButtons(): Map<PadButton, PadButton>? =
    when (this) {
        TouchControl.Ypad -> YPAD_BUTTONS
        TouchControl.Xpad -> XPAD_BUTTONS
        TouchControl.Cpad -> CPAD_BUTTONS
        else -> null
    }

/** Whether every pad button this control presses is in [pressed]; the D-pad and the actions never are. */
fun TouchControl.isPressedIn(pressed: Set<PadButton>): Boolean = buttons.isNotEmpty() && pressed.containsAll(buttons)

/** This control drawn at [size] times its nominal size around [center]. */
fun TouchControl.shapeAround(
    center: Point,
    size: Float,
): Shape {
    val scaledWidth = width * size
    val scaledHeight = height * size
    return when (outline) {
        Outline.Round -> Circle(center, scaledWidth / 2)
        Outline.KidneyRight -> kidneyAround(center, size, Bulge.Right)
        Outline.KidneyUp -> kidneyAround(center, size, Bulge.Up)
        Outline.Rectangle ->
            Rect(
                center.x - scaledWidth / 2,
                center.y - scaledHeight / 2,
                center.x + scaledWidth / 2,
                center.y + scaledHeight / 2,
            )
    }
}
