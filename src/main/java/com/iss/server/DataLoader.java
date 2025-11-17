package com.iss.server;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

//this method scraps the information from the file and makes clases
public class DataLoader {
  private List<City> cityList = new ArrayList<>();

  public DataLoader(String path) throws FileNotFoundException, IOException {
    try (BufferedReader br = new BufferedReader(new FileReader(path))) {
      String line = br.readLine();

      while ((line = br.readLine()) != null) {

        String[] value = line.split(";");
        String cityName = value[1].trim();
        String code = value[2].trim();
        String countryName = value[3].trim();
        int popu = parseIntSafe(value[4].trim());
        String timeZone = value[5].trim();
        String coor = value[6].trim();

        City city = new City(cityName, code, countryName, popu, timeZone, coor);
        cityList.add(city);

      }

    }
  }

  private int parseIntSafe(String s) {
    try {
      return Integer.parseInt(s);
    } catch (Exception e) {
      return 0;
    }
  }

  public List<City> getListCities() {
    return this.cityList;
  }
}
