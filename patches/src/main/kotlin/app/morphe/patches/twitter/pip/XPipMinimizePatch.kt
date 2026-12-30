package app.morphe.patches.twitter.pip

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element

private val xPipResourcePatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { document ->
            val activities = document.getElementsByTagName("activity")
            for (i in 0 until activities.length) {
                val node = activities.item(i)
                if (node is Element) {
                    val name = node.getAttribute("android:name")
                    if (name.isNotEmpty()) {
                        node.setAttribute("android:supportsPictureInPicture", "true")
                        node.setAttribute("android:resizeableActivity", "true")
                    }
                }
            }
        }
    }
}

@Suppress("unused")
val xPipMinimizePatch = bytecodePatch(
    name = "Force PiP",
    description = "Brings back automatic Picture-in-Picture while playing videos in X",
    default = true,
) {
    compatibleWith(Compatibility(packageName = "com.twitter.android", name = "Force PiP"))
    dependsOn(xPipResourcePatch)
    extendWith("extensions/extension.mpe")

    execute {
        val lifecycleTypes = mutableSetOf<String>()
        val pipCallerTypes = mutableSetOf<String>()

        classDefForEach { classDef ->
            val type = classDef.type
            if (type.startsWith("Lapp/morphe/")) return@classDefForEach
            if (type.startsWith("Landroid/") && !type.startsWith("Landroidx/")) return@classDefForEach

            var hasLifecycle = false
            var callsSetPip = false

            classDef.methods.forEach { m ->
                val impl = m.implementation ?: return@forEach
                if (
                    (m.name == "onCreate" && m.parameterTypes == listOf("Landroid/os/Bundle;"))
                    || (m.name == "onStart" && m.parameterTypes.isEmpty())
                    || (m.name == "onResume" && m.parameterTypes.isEmpty())
                    || (m.name == "onPostResume" && m.parameterTypes.isEmpty())
                    || (m.name == "onUserLeaveHint" && m.parameterTypes.isEmpty())
                ) {
                    hasLifecycle = true
                }
                if (!callsSetPip) {
                    callsSetPip = impl.instructions.any { insn ->
                        if (insn is ReferenceInstruction && insn.reference is MethodReference) {
                            val ref = insn.reference as MethodReference
                            ref.name == "setPictureInPictureParams" && ref.parameterTypes == listOf("Landroid/app/PictureInPictureParams;")
                        } else false
                    }
                }
            }

            if (hasLifecycle) lifecycleTypes.add(type)
            if (callsSetPip) pipCallerTypes.add(type)
        }

        pipCallerTypes.forEach { targetType ->
            val mutableClass = mutableClassDefByOrNull { it.type == targetType } ?: return@forEach
            mutableClass.methods.forEach { method ->
                val impl = method.implementation ?: return@forEach
                val insns = impl.instructions.toList()
                for (i in insns.indices) {
                    val insn = insns[i]
                    if (insn is ReferenceInstruction && insn is FiveRegisterInstruction && insn.reference is MethodReference) {
                        val ref = insn.reference as MethodReference
                        if (
                            (insn.opcode == Opcode.INVOKE_VIRTUAL || insn.opcode == Opcode.INVOKE_SUPER)
                            && ref.name == "setPictureInPictureParams"
                            && ref.parameterTypes == listOf("Landroid/app/PictureInPictureParams;")
                        ) {
                            val regC = insn.registerC
                            val regD = insn.registerD
                            method.replaceInstruction(
                                i,
                                "invoke-static {v${regC}, v${regD}}, Lapp/morphe/extension/twitter/PipHelper;->setForcedPipParams(Landroid/app/Activity;Landroid/app/PictureInPictureParams;)V"
                            )
                        }
                    }
                }
            }
        }

        lifecycleTypes.forEach { targetType ->
            val mutableClass = mutableClassDefByOrNull { it.type == targetType } ?: return@forEach
            mutableClass.methods.forEach { method ->
                if (method.implementation == null) return@forEach
                when {
                    method.name == "onCreate" && method.parameterTypes == listOf("Landroid/os/Bundle;") -> {
                        method.addInstruction(
                            0,
                            "invoke-static/range {p0 .. p0}, Lapp/morphe/extension/twitter/PipHelper;->applyAutoEnter(Ljava/lang/Object;)V"
                        )
                    }
                    (method.name == "onStart" || method.name == "onResume" || method.name == "onPostResume") && method.parameterTypes.isEmpty() -> {
                        method.addInstruction(
                            0,
                            "invoke-static/range {p0 .. p0}, Lapp/morphe/extension/twitter/PipHelper;->applyAutoEnter(Ljava/lang/Object;)V"
                        )
                    }
                    method.name == "onUserLeaveHint" && method.parameterTypes.isEmpty() -> {
                        method.addInstruction(
                            0,
                            "invoke-static/range {p0 .. p0}, Lapp/morphe/extension/twitter/PipHelper;->tryEnterPip(Ljava/lang/Object;)V"
                        )
                    }
                }
            }
        }
    }
}
