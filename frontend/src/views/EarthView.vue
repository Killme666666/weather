<template>
  <div class="earth-container">
    <iframe ref="earthFrame" src="/earth/index.html" class="earth-iframe" frameborder="0" scrolling="no"></iframe>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue';

const earthFrame = ref(null);

onMounted(() => {
  // 可以在这里与 iframe 进行通信，如果需要的话
});
</script>

<style scoped>
.earth-container {
  width: 100%;
  height: calc(100vh - 60px);
  /* 减去导航栏高度 */
  overflow: hidden;
  background: #000;
}

.earth-iframe {
  width: 100%;
  height: 100%;
  border: none;
}
</style>

<script>
export default {
  name: 'EarthView'
};
</script>
