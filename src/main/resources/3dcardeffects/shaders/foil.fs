#ifdef GL_ES
#define LOWP lowp
precision mediump float;
#else
#define LOWP
#endif

//SpriteBatch will use texture unit 0
uniform sampler2D u_texture;
uniform sampler2D u_noise;
uniform sampler2D u_spectrum;
uniform vec3 u_normal;
uniform vec2 u_screenSize;
uniform vec2 u_cardPosition;
uniform vec2 u_cardScale;
uniform vec2 u_noiseDiff;
uniform float u_spectrumAlpha;
uniform float u_negativeFactor;

//"in" varyings from our vertex shader
varying vec4 v_color;
varying vec2 v_texCoord;
varying vec4 v_position;
varying vec4 v_transPosition;

void main() {
    vec4 texColor = texture2D(u_texture, v_texCoord);
    vec3 pStart = (v_transPosition / v_transPosition.w).xyz;
    pStart.y = pStart.y / u_screenSize.x * u_screenSize.y;
    vec3 pointer = normalize(vec3(0.0, 0.0, -1.0) - pStart);
    float projection = dot(u_normal, pointer);
    if (projection > 0.0) {
        vec2 cardDiff = (v_position.xy - u_cardPosition) / u_cardScale;
        vec4 noiseColor = texture2D(u_noise, cardDiff + u_noiseDiff);

        float spectrumDiff = 1.0 / projection - 1.0;
        vec4 spectrumColor = texture2D(u_spectrum, vec2(spectrumDiff * 5.0) + (noiseColor.r - 0.5) * 0.5);

        if (u_negativeFactor <= 0.0) {
            gl_FragColor = texColor * v_color * vec4(0.9, 0.9, 1.1, 1.0) + vec4(spectrumColor.xyz, 0.0) * u_spectrumAlpha * projection * texColor.a;
        } else {
            vec4 tmpColor = texColor * v_color + vec4(spectrumColor.xyz, 0.0) * u_spectrumAlpha * projection;
            gl_FragColor = vec4(vec3(1.0, 1.0, 1.0) * u_negativeFactor - tmpColor.rgb * vec3(0.9, 0.9, 0.8) * (u_negativeFactor * 2.0 - 1.0), 1.0) * tmpColor.a;
        }
    } else {
        gl_FragColor = texColor * v_color;
    }
}
