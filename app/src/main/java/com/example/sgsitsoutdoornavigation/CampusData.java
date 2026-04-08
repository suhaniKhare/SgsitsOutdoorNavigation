package com.example.sgsitsoutdoornavigation;

import com.google.android.gms.maps.model.LatLng;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CampusData {

    private static final Map<String, LatLng> sgsitsLocations = new HashMap<>() ;

    static {
        // Suhani, add all your SGSITS points here
        sgsitsLocations.put("GOLDEN GATE", new LatLng(22.726196, 75.874192));
        sgsitsLocations.put("ATC BUILDING", new LatLng(22.726025, 75.873254));
        sgsitsLocations.put("LT BUILDING", new LatLng(22.725745, 75.873433));
        sgsitsLocations.put("CAFE 91", new LatLng(22.725681, 75.873546));
        sgsitsLocations.put("SGSITS ALUMINI ASSOCIATION", new LatLng(22.725681, 75.871986));
        sgsitsLocations.put("LIBRARY", new LatLng(22.725701, 75.871381));

    }

    public static LatLng getCoords(String name) {
        return sgsitsLocations.get(name) ;
    }

    // this method gives shrishty a list of names of all the avaialale destination coordinates .

    public static List<String> getAllNames(){

        List<String> result = new ArrayList<>() ;

        for(String name : sgsitsLocations.keySet()) {

            result.add(name) ;

        }

        return result ;

    }
}
