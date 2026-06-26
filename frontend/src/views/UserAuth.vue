<template>
  <div class="login-container">
    <el-card class="login-card">
      <template #header>
        <div class="card-header">
          <span>{{ isLogin ? '登录' : '注册' }}</span>
        </div>
      </template>

      <el-form :model="form" :rules="rules" ref="formRef" label-width="80px">
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="请输入邮箱"></el-input>
        </el-form-item>

        <el-form-item label="密码" prop="password">
          <el-input v-model="form.password" type="password" placeholder="请输入密码"></el-input>
        </el-form-item>

        <template v-if="!isLogin">
          <el-form-item label="验证码" prop="code">
            <div class="code-input">
              <el-input v-model="form.code" placeholder="邮箱验证码"></el-input>
              <el-button @click="handleSendCode" :disabled="sending">{{ sending ? `${count}s` : '发送' }}</el-button>
            </div>
          </el-form-item>

          <el-form-item label="验证" prop="captcha">
            <el-button type="primary" plain @click="showCaptcha = true">点击进行人机验证</el-button>
            <span v-if="form.captchaVerification" class="verified">已通过验证</span>
          </el-form-item>
        </template>

        <el-form-item>
          <el-button type="primary" @click="handleSubmit" class="submit-btn">{{ isLogin ? '立即登录' : '立即注册' }}</el-button>
          <div class="switch-link">
            <el-link type="info" @click="isLogin = !isLogin">{{ isLogin ? '没有账号？去注册' : '已有账号？去登录' }}</el-link>
          </div>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 简易占位：这里实际应集AJ-Captcha 的前端组-->
    <el-dialog v-model="showCaptcha" title="人机验证" width="400px">
      <div style="text-align: center; padding: 20px;">
        <p>这里将显示 AJ-Captcha 的点选滑块组件</p>
        <el-button type="success" @click="mockVerify">模拟验证通过</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
export default {
  name: 'UserAuth'
};
</script>

<script setup>
import { ref, reactive } from 'vue';
import { ElMessage } from 'element-plus';
import { login, register, sendCode } from '@/api/auth';
import { useRouter } from 'vue-router';

const router = useRouter();
const isLogin = ref(true);
const showCaptcha = ref(false);
const formRef = ref(null);
const sending = ref(false);
const count = ref(60);

const form = reactive({
  email: '',
  password: '',
  code: '',
  captchaVerification: ''
});

const rules = {
  email: [{ required: true, message: '请输入邮箱', trigger: 'blur' }, { type: 'email', message: '格式不正确', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }, { min: 6, message: '至少6位', trigger: 'blur' }],
  code: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
};

const handleSendCode = async () => {
  if (!form.email) return ElMessage.warning('请先输入邮箱');
  try {
    await sendCode(form.email, isLogin.value ? 'LOGIN' : 'REGISTER');
    ElMessage.success('验证码已发送');
    sending.value = true;
    const timer = setInterval(() => {
      count.value--;
      if (count.value <= 0) {
        clearInterval(timer);
        sending.value = false;
        count.value = 60;
      }
    }, 1000);
  } catch (err) {
    console.error('发送验证码失败', err);
  }
};

const mockVerify = () => {
  form.captchaVerification = 'mock_token_for_demo';
  showCaptcha.value = false;
  ElMessage.success('验证成功');
};

const handleSubmit = async () => {
  await formRef.value.validate(async (valid) => {
    if (valid) {
      try {
        const res = isLogin.value ? await login(form) : await register(form);
        localStorage.setItem('token', res.data.token);
        ElMessage.success(isLogin.value ? '登录成功' : '注册成功');
        router.push('/');
      } catch (err) {
        console.error('提交失败', err);
      }
    }
  });
};
</script>

<style scoped>
.login-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  background-color: #f5f7fa;
}

.login-card {
  width: 450px;
}

.code-input {
  display: flex;
  gap: 10px;
}

.submit-btn {
  width: 100%;
}

.switch-link {
  margin-top: 15px;
  text-align: center;
}

.verified {
  color: #67c23a;
  margin-left: 10px;
  font-size: 12px;
}
</style>
