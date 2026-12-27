package com.jarbas.tamagotchi

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.AttributeSet
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

class BattleArena3DView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : GLSurfaceView(context, attrs) {

    private val renderer = ArenaRenderer()

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun triggerAttack(fromPlayer: Boolean, colorRgb: FloatArray) {
        renderer.beamFromPlayer = fromPlayer
        renderer.beamColor = colorRgb
        renderer.beamTimer = 1.0f
        renderer.shakeTimer = if (fromPlayer) 0.25f else 0.75f
    }

    fun setBattleHp(playerRatio: Float, enemyRatio: Float) {
        renderer.playerHpRatio = playerRatio.coerceIn(0f, 1f)
        renderer.enemyHpRatio = enemyRatio.coerceIn(0f, 1f)
    }

    private class ArenaRenderer : Renderer {
        private val proj = FloatArray(16)
        private val view = FloatArray(16)
        private val mvp = FloatArray(16)
        private val model = FloatArray(16)

        private var program = 0
        private var posHandle = 0
        private var mvpHandle = 0
        private var colorHandle = 0

        private var time = 0f
        @Volatile var beamFromPlayer = true
        @Volatile var beamColor = floatArrayOf(0.22f, 0.74f, 0.97f)
        @Volatile var beamTimer = 0f
        @Volatile var shakeTimer = 0f
        @Volatile var playerHpRatio = 1f
        @Volatile var enemyHpRatio = 1f

        private val cubeCoords = floatArrayOf(
            -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,  0.5f, -0.5f,
            -0.5f, -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f, -0.5f, -0.5f,
            -0.5f,  0.5f, -0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f,
            -0.5f,  0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f, -0.5f,  0.5f, -0.5f,  0.5f,  0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f,  0.5f,  0.5f, -0.5f,  0.5f, -0.5f,
             0.5f, -0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f, -0.5f,  0.5f,
             0.5f, -0.5f, -0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f,  0.5f
        )

        private val cubeBuffer: FloatBuffer = ByteBuffer.allocateDirect(cubeCoords.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(cubeCoords); position(0) }

        private val vShader = "uniform mat4 uMVP; attribute vec4 aPos; void main() { gl_Position = uMVP * aPos; }"
        private val fShader = "precision mediump float; uniform vec4 uColor; void main() { gl_FragColor = uColor; }"

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0.05f, 0.08f, 0.14f, 1f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            val vs = compile(GLES20.GL_VERTEX_SHADER, vShader)
            val fs = compile(GLES20.GL_FRAGMENT_SHADER, fShader)
            program = GLES20.glCreateProgram().also {
                GLES20.glAttachShader(it, vs); GLES20.glAttachShader(it, fs); GLES20.glLinkProgram(it)
            }
            posHandle = GLES20.glGetAttribLocation(program, "aPos")
            mvpHandle = GLES20.glGetUniformLocation(program, "uMVP")
            colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height.coerceAtLeast(1))
            Matrix.perspectiveM(proj, 0, 52f, width.toFloat() / height.coerceAtLeast(1).toFloat(), 0.5f, 40f)
            Matrix.setLookAtM(view, 0, 0f, 3.6f, 7.2f, 0f, 0.2f, -1.2f, 0f, 1f, 0f)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            GLES20.glUseProgram(program)
            time += 0.04f
            beamTimer = (beamTimer - 0.045f).coerceAtLeast(0f)
            shakeTimer = (shakeTimer - 0.04f).coerceAtLeast(0f)
            val shakeX = if (shakeTimer > 0f) (sin(time * 28.0) * 0.14 * shakeTimer).toFloat() else 0f

            drawBox(0f, -0.95f, -1.0f, 7.6f, 0.25f, 7.2f, 0.13f, 0.19f, 0.28f)
            drawBox(-1.6f, -0.72f, 0.8f, 2.5f, 0.22f, 2.5f, 0.16f, 0.38f, 0.52f)
            val bobP = (sin(time * 2.2) * 0.08).toFloat()
            val pScale = 0.65f + (playerHpRatio * 0.35f)
            drawBox(-1.6f + shakeX, -0.05f + bobP, 0.8f, 1.15f * pScale, 1.25f * pScale, 1.15f * pScale, 0.78f, 0.12f, 0.12f)
            drawBox(-1.6f + shakeX, 0.68f + bobP, 0.8f, 0.85f, 0.32f, 0.85f, 0.96f, 0.62f, 0.04f)

            drawBox(1.7f, -0.72f, -2.4f, 2.4f, 0.22f, 2.4f, 0.45f, 0.20f, 0.25f)
            val bobE = (cos(time * 2.0) * 0.08).toFloat()
            val eScale = 0.65f + (enemyHpRatio * 0.35f)
            drawBox(1.7f, -0.05f + bobE, -2.4f, 1.15f * eScale, 1.2f * eScale, 1.15f * eScale, 0.35f, 0.22f, 0.68f)

            if (beamTimer > 0f) {
                val t = 1f - beamTimer
                val bx = if (beamFromPlayer) -1.6f + t * 3.3f else 1.7f - t * 3.3f
                val bz = if (beamFromPlayer) 0.8f - t * 3.2f else -2.4f + t * 3.2f
                val by = 0.05f + sin(t * Math.PI).toFloat() * 0.35f
                drawBox(bx, by, bz, 0.42f, 0.42f, 0.42f, beamColor[0], beamColor[1], beamColor[2])
            }
        }

        private fun drawBox(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
            Matrix.setIdentityM(model, 0)
            Matrix.translateM(model, 0, x, y, z)
            Matrix.scaleM(model, 0, sx, sy, sz)
            val vp = FloatArray(16)
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
            Matrix.multiplyMM(mvp, 0, vp, 0, model, 0)
            GLES20.glUniformMatrix4fv(mvpHandle, 1, false, mvp, 0)
            GLES20.glUniform4f(colorHandle, r, g, b, 1f)
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 0, cubeBuffer)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, cubeCoords.size / 3)
            GLES20.glDisableVertexAttribArray(posHandle)
        }

        private fun compile(type: Int, src: String): Int = GLES20.glCreateShader(type).also {
            GLES20.glShaderSource(it, src); GLES20.glCompileShader(it)
        }
    }
}
