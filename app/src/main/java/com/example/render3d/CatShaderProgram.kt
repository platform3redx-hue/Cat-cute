package com.example.render3d

import android.opengl.GLES20

class CatShaderProgram {

    val programId: Int
    val uMvpMatrix: Int
    val uModelMatrix: Int
    val uColor: Int
    val uLightDir: Int
    val uCameraPos: Int
    val uSpecular: Int
    val uEmission: Int
    val uAmbientTint: Int
    val aPosition: Int
    val aNormal: Int

    init {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vs)
            GLES20.glAttachShader(prog, fs)
            GLES20.glLinkProgram(prog)
        }
        uMvpMatrix = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uModelMatrix = GLES20.glGetUniformLocation(programId, "uModelMatrix")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uCameraPos = GLES20.glGetUniformLocation(programId, "uCameraPos")
        uSpecular = GLES20.glGetUniformLocation(programId, "uSpecular")
        uEmission = GLES20.glGetUniformLocation(programId, "uEmission")
        uAmbientTint = GLES20.glGetUniformLocation(programId, "uAmbientTint")
        aPosition = GLES20.glGetAttribLocation(programId, "aPosition")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
    }

    fun use() {
        GLES20.glUseProgram(programId)
    }

    private fun compileShader(type: Int, code: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, code)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMvpMatrix;
            uniform mat4 uModelMatrix;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vWorldPos;
            varying vec3 vWorldNorm;

            void main() {
                vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNorm = normalize(mat3(uModelMatrix) * aNormal);
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uLightDir;
            uniform vec3 uCameraPos;
            uniform float uSpecular;
            uniform float uEmission;
            uniform vec3 uAmbientTint;
            varying vec3 vWorldPos;
            varying vec3 vWorldNorm;

            void main() {
                vec3 N = normalize(vWorldNorm);
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 H = normalize(L + V);

                // Soft wrapped cartoon diffuse + warm bounce fill
                float diff = max(dot(N, L), 0.0) * 0.72 + 0.28;
                float bounce = max(dot(N, vec3(0.0, -1.0, 0.2)), 0.0) * 0.16;

                // Specular highlight
                float spec = pow(max(dot(N, H), 0.0), 28.0) * uSpecular;

                // Soft studio rim light so character pops cleanly
                float rim = pow(1.0 - max(dot(N, V), 0.0), 2.6) * 0.24 * (0.5 + uSpecular);

                vec3 litColor = uColor.rgb * (diff * uAmbientTint + bounce * vec3(1.0, 0.94, 0.88))
                    + vec3(1.0, 0.98, 0.95) * (spec + rim)
                    + uColor.rgb * uEmission;

                gl_FragColor = vec4(clamp(litColor, 0.0, 1.0), uColor.a);
            }
        """
    }
}
