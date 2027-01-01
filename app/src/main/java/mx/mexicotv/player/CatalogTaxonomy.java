package mx.mexicotv.player;
import java.text.Normalizer;
import java.util.Locale;
/** Normaliza categorías de TV, VOD y radio sin depender del idioma de la fuente. */
final class CatalogTaxonomy {
 private CatalogTaxonomy() {}
 static String classify(String kind,String rawCategory,String title) {
  String raw=clean(rawCategory), text=clean((rawCategory==null?"":rawCategory)+" "+(title==null?"":title));
  if("radio".equals(kind)) {
   if(has(text,"regional mexicano","regional mexican","banda","nortena","ranchera","grupera"))return "Regional Mexicano";
   if(has(text,"cumbia","sonidera"))return "Cumbia";
   if(has(text,"noticias","news","informativo"))return "Noticias";
   if(has(text,"deportes","sports","futbol"))return "Deportes";
   if(has(text,"pop","top 40"))return "Pop";
   if(has(text,"rock","metal"))return "Rock";
   if(has(text,"electronica","electronic","dance","house","techno"))return "Electrónica";
   if(has(text,"jazz","blues"))return "Jazz y Blues";
   if(has(text,"clasica","classical","opera"))return "Clásica";
   if(has(text,"religiosa","cristiana","gospel"))return "Religiosa";
   if(has(text,"infantil","kids","children"))return "Infantil";
   if(has(text,"comunitaria","community","local"))return "Comunitaria";
   if(has(text,"latina","latin","salsa","merengue","bachata"))return "Latina";
   return raw.isEmpty()?"Sin clasificar":"Música Variada";
  }
  if("movie".equals(kind)||"series".equals(kind)) {
   if(has(text,"accion","action"))return "Acción";
   if(has(text,"aventura","adventure"))return "Aventura";
   if(has(text,"animacion","animation","anime"))return "Animación";
   if(has(text,"comedia","comedy"))return "Comedia";
   if(has(text,"crimen","crime","policiac"))return "Crimen";
   if(has(text,"documental","documentary"))return "Documental";
   if(has(text,"drama"))return "Drama";
   if(has(text,"familia","family","infantil","kids"))return "Familiar";
   if(has(text,"fantasia","fantasy"))return "Fantasía";
   if(has(text,"historia","history","historical"))return "Histórica";
   if(has(text,"terror","horror","suspenso","thriller"))return "Terror y Suspenso";
   if(has(text,"musica","music","concierto"))return "Musical";
   if(has(text,"misterio","mystery"))return "Misterio";
   if(has(text,"romance","romantica"))return "Romance";
   if(has(text,"ciencia ficcion","sci fi","scifi"))return "Ciencia ficción";
   if(has(text,"guerra","war"))return "Bélica";
   if(has(text,"western"))return "Western";
   return raw.isEmpty()?"Sin clasificar":"Otros";
  }
  if("live".equals(kind)) {
   if(has(text,"noticias","news","informativo"))return "Noticias";
   if(has(text,"deportes","sports","futbol"))return "Deportes";
   if(has(text,"documental","documentary","documentaries"))return "Documentales";
   if(has(text,"peliculas","movies","cine","cinema"))return "Cine";
   if(has(text,"series"))return "Series";
   if(has(text,"infantil","kids","children","cartoon","animacion"))return "Infantil y Animación";
   if(has(text,"musica","music","radio"))return "Música";
   if(has(text,"educacion","education","ciencia","science"))return "Educación y Ciencia";
   if(has(text,"cultura","culture","arte","arts"))return "Cultura";
   if(has(text,"relig","faith","iglesia"))return "Religión";
   if(has(text,"entretenimiento","entertainment","variety"))return "Entretenimiento";
   if(has(text,"regional","local","community"))return "Locales y Regionales";
   if(has(text,"general"))return "General";
   return raw.isEmpty()?"Sin clasificar":"Otros";
  }
  return raw.isEmpty()?"Sin clasificar":raw;
 }
 private static boolean has(String text,String...needles){for(String n:needles)if(text.contains(clean(n)))return true;return false;}
 private static String clean(String s){if(s==null)return "";return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").trim();}
}
