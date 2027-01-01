package mx.mexicotv.player;
public final class CatalogTaxonomyTest {
 public static void main(String[] args) {
  check("live","News","Noticias 24","Noticias");
  check("live","Sports","ESPN Deportes","Deportes");
  check("live","Documentaries","Discovery Channel","Documentales");
  check("live","Kids","Cartoon Network","Infantil y Animación");
  check("movie","Action","The Action Movie","Acción");
  check("movie","Science Fiction","Sci-Fi title","Ciencia ficción");
  check("series","Comedy","Comedy show","Comedia");
  check("radio","Regional Mexican","Banda en vivo","Regional Mexicano");
  check("radio","Cumbia","Cumbia Mix","Cumbia");
  check("radio","News","Noticias radio","Noticias");
  check("movie","","Contenido desconocido","Sin clasificar");
  System.out.println("CatalogTaxonomyTest OK");
 }
 static void check(String k,String c,String n,String expected){String actual=CatalogTaxonomy.classify(k,c,n);if(!expected.equals(actual))throw new AssertionError(actual+" != "+expected);}
}
