package com.example.aishopping.member;

import lombok.Getter;

@Getter
public enum MemberRole {
  USER("ROLE_USER"),
  ADMIN("ROLE_ADMIN");

  MemberRole(String value) {
    this.value = value;
  }

  private final String value;
}
