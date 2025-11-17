
package com.iss.server;

import java.rmi.Remote;
import java.rmi.RemoteException;
import java.util.List;

/** 
 * the server interface
 * the client RMI methods returns a list of int with results, execution time in Ms and waiting time in Ms
 */
public interface ServerInterface extends Remote {
  int Add(int var1, int var2) throws RemoteException;

  List<Integer> getPopulationofCountry(String countryName, int clientZone) throws RemoteException;

  List<Integer>  getNumberofCities(String countryName, int threshold, String comp, int clientZone) throws RemoteException;

  List<Integer>  getNumberofCountries(int citycount, int threshold, String comp, int clientZone) throws RemoteException;

  List<Integer>  getNumberofCountriesMM(int citycount, int minpopulation, int maxpopulation, int clientZone)
      throws RemoteException;

  int portNumber() throws RemoteException;
  int zoneNumber() throws RemoteException;
  String adress() throws RemoteException;
  int waitingListSize() throws RemoteException;

}




