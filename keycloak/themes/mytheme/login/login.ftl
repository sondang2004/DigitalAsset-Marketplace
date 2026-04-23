<#import "template.ftl" as layout>
<@layout.registrationLayout displayInfo=false displayMessage=false; section>

<#if section = "form">
<div class="container">
  <div class="card">

    <h2>Create Account</h2>

    <div class="social-login">
      <button class="social google">Google</button>
      <button class="social facebook">Facebook</button>
      <button class="social linkedin">LinkedIn</button>
    </div>

    <form action="${url.loginAction}" method="post">
      
      <input type="text" name="username" placeholder="Your email" />
      
      <input type="password" name="password" placeholder="Set your password" />

      <button type="submit" class="btn-primary">Sign In</button>
    </form>

  </div>
</div>
</#if>

</@layout.registrationLayout>
