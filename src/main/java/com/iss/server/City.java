package com.iss.server;

public class City {
  String name;
  String countryCode;
  String countryName;
  int population;
  String timeZone;
  String coordinates;

  public City(String name, String countryCode, String countryName, int population, String timeZone,
      String coordinates) {
    this.name = name;
    this.countryCode = countryCode;
    this.countryName = countryName;
    this.population = population;
    this.timeZone = timeZone;
    this.coordinates = coordinates;

  }
}
