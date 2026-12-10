package com.tarjamp.music;
public final class SearchMatchTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){check(SearchMatch.score("Aurora","Aurora","")>SearchMatch.score("Aurora","Runaway","Aurora"));check(SearchMatch.score("аврора","Avrora","")>0);check(SearchMatch.score("cure flac","Cure for me","Aurora FLAC")>0);check(SearchMatch.score("runawy","Runaway","")>0);check(SearchMatch.score("2019","Runaway","2019")>0);check(SearchMatch.score("nonsense","Runaway","Aurora")==-1);check(SearchMatch.score("Café","Cafe","")>0);System.out.println("Search normalization, ranking and fuzzy matching verified");}
}
