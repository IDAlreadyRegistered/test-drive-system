<template>
  <header class="site-header">
    <RouterLink class="brand" to="/admin">TEST DRIVE<span>门店管理</span></RouterLink>
    <nav aria-label="管理导航"><RouterLink to="/">返回客户首页</RouterLink></nav>
  </header>
  <main class="admin-main"><RouterView /></main>
  <footer>管理界面骨架 · 尚未接入管理员身份与业务数据</footer>
</template>
