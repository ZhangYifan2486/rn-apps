<script setup>
import '@ozcanyldzhn/liquid-glass-js'
import '@ozcanyldzhn/liquid-glass-js/css'

defineProps({
  radius: { type: [String, Number], default: 16 },
  ior: { type: [String, Number], default: 2.6 },
  thickness: { type: [String, Number], default: 80 },
  bezel: { type: [String, Number], default: 40 },
  blur: { type: [String, Number], default: 8 },
  surfaceFn: { type: String, default: 'convex_squircle' },
  tintColor: { type: String, default: '#f5f8ff' },
  tintOpacity: { type: [String, Number], default: 42 },
  specularOpacity: { type: [String, Number], default: 0.3 },
  outerShadowBlur: { type: [String, Number], default: 32 },
  engine: { type: String, default: 'svg' },
})
</script>

<template>
  <liquid-glass
    :radius="radius"
    :ior="ior"
    :thickness="thickness"
    :bezel="bezel"
    :blur="blur"
    :surface-fn="surfaceFn"
    :tint-color="tintColor"
    :tint-opacity="tintOpacity"
    :specular-opacity="specularOpacity"
    :outer-shadow-blur="outerShadowBlur"
    :engine="engine"
  >
    <slot />
  </liquid-glass>
</template>
