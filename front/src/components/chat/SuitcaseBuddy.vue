<script setup>
/** 캐리어 캐릭터. 처음 안내(HomeTour)에 나오는 그림과 같은 모양이다. happy 면 눈웃음을 짓는다. */
defineProps({ happy: { type: Boolean, default: false } })
</script>

<template>
  <svg viewBox="0 0 120 112" fill="none" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
    <ellipse cx="59" cy="103" rx="41" ry="5" fill="#173852" opacity=".13"/>
    <g stroke="#14334a" stroke-width="4">
      <path d="M43 30V10h31v20"/>
      <path d="M45 10h27" stroke-width="9"/>
      <path d="M36 91v7m46-7v7" stroke-width="11"/>
      <path d="M23 68Q8 68 7 51M96 66q14-2 16-20" stroke-width="6"/>
      <rect x="24" y="25" width="77" height="67" rx="15" fill="#126471"/>
      <rect x="18" y="25" width="75" height="67" rx="15" fill="#48cec0"/>
    </g>
    <path d="M26 42q0-10 11-10h24" stroke="#abf6df" stroke-width="4"/>
    <path d="M21 73q0 16 13 16h44q11 0 12-16z" fill="#199e9e"/>
    <path d="M22 73h67" stroke="#14334a" stroke-width="3"/>
    <path d="M33 73v7" stroke="#ffda6e" stroke-width="5"/>
    <g stroke="#123449" stroke-width="5">
      <path :d="happy ? 'M33 52q5-9 10 0' : 'M39 47v6'"/>
      <path :d="happy ? 'M65 52q5-9 10 0' : 'M70 47v6'"/>
      <path d="M48 57q6 9 13 0" stroke-width="3.5"/>
    </g>
    <path d="M29 59h6m39 0h6" stroke="#ffad87" stroke-width="5"/>
    <g transform="rotate(-14 79 81)">
      <rect x="66" y="71" width="26" height="19" rx="4" fill="#fff5d9"/>
      <circle cx="83" cy="77" r="4" fill="#ff7957"/>
      <path d="M68 87l8-10 6 7 4-3 4 6" fill="#164862"/>
    </g>
    <g transform="rotate(12 74 13)">
      <path d="M74 10l14 9" stroke="#14334a" stroke-width="3"/>
      <path d="M85 13h12l10 10-15 15-10-10V16z" fill="#ffcd55" stroke="#14334a" stroke-width="2.5"/>
      <circle cx="88" cy="19" r="2" fill="#14334a"/>
      <path d="M90 28l7-7" stroke="#dd603f" stroke-width="3"/>
    </g>
  </svg>
</template>
