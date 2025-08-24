#ifdef GL_ES
#define LOWP lowp
precision mediump float;
#else
#define LOWP
#endif

//SpriteBatch will use texture unit 0
uniform sampler2D u_texture;
uniform vec3 u_normal;
uniform vec2 u_screenSize;
uniform vec2 u_cardPosition;
uniform vec2 u_cardScale;

//"in" varyings from our vertex shader
varying vec4 v_color;
varying vec2 v_texCoord;
varying vec4 v_position;
varying vec4 v_transPosition;

float calculateLight(vec3 light, vec3 viewPointer, vec3 normal) {
    float value = dot(normal, normalize(normalize(light) + normalize(viewPointer)));
    if (value < 0.0) {
        return 0.0;
    }
    return pow(value, 200.0);
}

void main() {
    vec3 pStart = (v_transPosition / v_transPosition.w).xyz;
    pStart.y = pStart.y / u_screenSize.x * u_screenSize.y;
    vec3 viewPointer = normalize(vec3(0.0, 0.0, -1.0) - pStart);

    vec3 pCenter = vec3(u_cardPosition.xy / u_screenSize * 2.0 - 1.0, 0.0);
    vec3 centerPointer = normalize(v_transPosition.xyz - pCenter);
    vec2 cardDiff = (v_position.xy - u_cardPosition) / u_cardScale;

    float light = 0.0;
    float numSubPixel = 5.0;
    float subPixelSize = 2.0 / numSubPixel;
    for (int x = -2; x <= 2; x++) {
        for (int y = -2; y <= 2; y++) {
            vec2 subPixelDiff = vec2(float(x) * subPixelSize, float(y) * subPixelSize);
            float weight = sin(length(cardDiff + subPixelDiff));
            float lightWeight = (cos(length(cardDiff + subPixelDiff)) + 1.0) / 2.0 * 0.8 + 0.2;
            vec3 newNormal = normalize(u_normal + weight * centerPointer);
            light += calculateLight(vec3(1.0, 0.7, -1.0), viewPointer, newNormal) * 2.0 * lightWeight;
            light += calculateLight(vec3(0.0, -2.2, -1.0), viewPointer, newNormal) * 1.2 * lightWeight;
            light += calculateLight(vec3(-1.3, 0.5, -1.0), viewPointer, newNormal) * 0.9 * lightWeight;
            light += calculateLight(vec3(-0.1, 0.1, -1.0), viewPointer, newNormal) * 0.1 * lightWeight;
        }
    }

    vec4 texColor = texture2D(u_texture, v_texCoord);
    gl_FragColor = texColor * v_color * vec4(0.9, 0.9, 1.1, 1.0) + light * vec4(0.8, 0.8, 1.0, 0.0) / numSubPixel / numSubPixel * texColor.a;
}
