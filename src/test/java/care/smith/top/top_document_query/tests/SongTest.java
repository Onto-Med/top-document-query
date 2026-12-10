package care.smith.top.top_document_query.tests;

import static org.junit.jupiter.api.Assertions.*;

import care.smith.top.model.Code;
import care.smith.top.model.Concept;
import care.smith.top.model.Expression;
import care.smith.top.model.NumberValue;
import care.smith.top.top_document_query.SONG;
import care.smith.top.top_document_query.adapter.elasticsearch.ElasticsearchSong;
import care.smith.top.top_document_query.functions.And;
import care.smith.top.top_document_query.functions.Dist;
import care.smith.top.top_document_query.functions.Not;
import care.smith.top.top_document_query.functions.Or;
import care.smith.top.top_document_query.functions.SubTree;
import care.smith.top.top_document_query.functions.XProd;
import care.smith.top.top_document_query.util.Entities;
import care.smith.top.top_document_query.util.Expressions;
import care.smith.top.top_document_query.util.builder.Cat;
import care.smith.top.top_document_query.util.builder.Exp;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SongTest {

  private final Logger log = LoggerFactory.getLogger(SongTest.class);

  Concept a =
      new Cat("a", false)
          .titleDe("a- de")
          .titleEn("a- en")
          .synonymDe("a1- de")
          .synonymEn("a1- en")
          .synonymDe("a2- de")
          .synonymEn("a2- en")
          .get();

  Concept b =
      new Cat("b", false)
          .titleDe("b-de")
          .titleEn("b-en")
          .synonymDe("b1-de")
          .synonymEn("b1-en")
          .synonymDe("b2-de")
          .synonymEn("b2-en")
          .get();

  Concept e =
      new Cat("e", false)
          .titleDe("e-de")
          .titleEn("e-en")
          .synonymDe("e1-de")
          .synonymEn("e1-en")
          .synonymDe("e2- de")
          .synonymEn("e2-en")
          .get();

  Concept d =
      new Cat("d", false)
          .titleDe("d-de")
          .titleEn("d-en")
          .synonymDe("d1-de")
          .synonymEn("d1-en")
          .synonymDe("d2-de")
          .synonymEn("d2-en")
          .subCategories(e)
          .get();

  Concept c =
      new Cat("c", false)
          .titleDe("c-de")
          .titleEn("c-en")
          .synonymDe("c1-de")
          .synonymEn("c1-en")
          .synonymDe("c2-de")
          .synonymEn("c2-en")
          .subCategories(d)
          .get();

  Concept f =
      new Cat("f", false)
          .titleDe("f-de")
          .titleEn("f-en")
          .synonymDe("f1-de")
          .synonymEn("f1-en")
          .synonymDe("f2- de")
          .synonymEn("f2-en")
          .get();

  Concept de_only = new Cat("de_only", false).titleDe("de_only").synonymDe("de_only_syn").get();

  Concept en_and_de =
      new Cat("en_and_de", false)
          .titleDe("de_title")
          .synonymDe("de_syn")
          .titleEn("en_title")
          .synonymEn("en_syn")
          .get();

  Entities concepts = Entities.of(a, b, c, d, e, f);
  Entities concepts_for_lang = Entities.of(de_only, en_and_de);

  @Test
  public void test1() {
    log.debug("===== Test 1 =====");
    Expression exp = And.of(Or.of(a, b), Not.of(c));
    String query =
        Expressions.getStringValue(
            ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp));
    assertEquals(
        "(((\"a- de\" OR \"a1- de\" OR \"a2- de\") OR (b-de OR b1-de OR b2-de)) AND NOT (c-de OR"
            + " c1-de OR c2-de))",
        query);
  }

  @Test
  public void test2() {
    log.debug("===== Test 2 =====");
    Expression exp = And.of(Or.of(a, b), Not.of(SubTree.of(c)));
    String query =
        Expressions.getStringValue(
            ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp));
    assertEquals(
        "(((\"a- de\" OR \"a1- de\" OR \"a2- de\") OR (b-de OR b1-de OR b2-de)) AND NOT (c-de OR"
            + " c1-de OR c2-de OR d-de OR d1-de OR d2-de OR e-de OR e1-de OR \"e2- de\"))",
        query);
  }

  @Test
  public void test3() {
    log.debug("===== Test 3 =====");
    Expression exp = And.of(Or.of(Dist.of(a, 5), Exp.of(b)), Not.of(c));
    String query =
        Expressions.getStringValue(
            ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp));
    assertEquals(
        "(((\"a- de\"~5 OR \"a1- de\"~5 OR \"a2- de\"~5) OR (b-de OR b1-de OR b2-de)) AND NOT (c-de"
            + " OR c1-de OR c2-de))",
        query);
  }

  @Test
  public void test4() {
    log.debug("===== Test 4 =====");
    Expression exp = And.of(XProd.of(a, b), Not.of(c));
    String query =
        Expressions.getStringValue(
            ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp));
    assertEquals(
        "((\"a- de b-de\" OR \"a- de b1-de\" OR \"a- de b2-de\" OR \"a1- de b-de\" OR \"a1- de"
            + " b1-de\" OR \"a1- de b2-de\" OR \"a2- de b-de\" OR \"a2- de b1-de\" OR \"a2- de"
            + " b2-de\") AND NOT (c-de OR c1-de OR c2-de))",
        query);
  }

  @Test
  public void test5() {
    log.debug("===== Test 5 =====");
    Expression exp = And.of(Dist.of(XProd.of(a, b), 2), Not.of(c));
    String query =
        Expressions.getStringValue(
            ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp));
    assertEquals(
        "((\"a- de b-de\"~2 OR \"a- de b1-de\"~2 OR \"a- de b2-de\"~2 OR \"a1- de b-de\"~2 OR \"a1-"
            + " de b1-de\"~2 OR \"a1- de b2-de\"~2 OR \"a2- de b-de\"~2 OR \"a2- de b1-de\"~2 OR"
            + " \"a2- de b2-de\"~2) AND NOT (c-de OR c1-de OR c2-de))",
        query);
  }

  @Test
  public void test6() {
    log.debug("===== Test 6 =====");
    Expression exp = And.of(Or.of(a, b), Not.of(And.of(c, f)));
    Expression genExp = ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp);
    String query = Expressions.getStringValue(genExp);
    assertEquals(
        "(((\"a- de\" OR \"a1- de\" OR \"a2- de\") OR (b-de OR b1-de OR b2-de)) AND NOT ((c-de OR"
            + " c1-de OR c2-de) AND (f-de OR f1-de OR \"f2- de\")))",
        query);
  }

  @Test
  public void test7() {
    log.debug("===== Test 7 =====");
    Expression exp1 = SubTree.of(c, 1);
    Expression genExp1 = ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp1);
    String query1 = Expressions.getStringValue(genExp1);
    assertEquals("(c-de OR c1-de OR c2-de OR d-de OR d1-de OR d2-de)", query1);

    Expression exp2 = SubTree.of(c, 0);
    Expression genExp2 = ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp2);
    String query2 = Expressions.getStringValue(genExp2);
    assertEquals("(c-de OR c1-de OR c2-de)", query2);

    Expression exp3 = SubTree.of(c, -1);
    Expression genExp3 = ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp3);
    String query3 = Expressions.getStringValue(genExp3);
    assertEquals(
        "(c-de OR c1-de OR c2-de OR d-de OR d1-de OR d2-de OR e-de OR e1-de OR \"e2- de\")",
        query3);
  }

  private String subtreeQuery(Expression expression) {
    return Expressions.getStringValue(
        ElasticsearchSong.get().concepts(concepts).lang("de").generate(expression));
  }

  @Test
  public void test_subtree_factory_compatibility_and_metadata() {
    String wholeTree = subtreeQuery(SubTree.of(c));
    for (Expression expression :
        List.of(
            SubTree.of(Exp.of(c)),
            SubTree.of("c"),
            SubTree.of(c, -1),
            SubTree.of(Exp.of(c), -1),
            SubTree.of("c", -1),
            SubTree.of(c, -1, 0),
            SubTree.of(Exp.of(c), -1, 0),
            SubTree.of("c", -1, 0))) {
      assertEquals(wholeTree, subtreeQuery(expression));
    }
    for (int maximum : List.of(0, 1, 2, -1, -2, Integer.MIN_VALUE)) {
      assertEquals(subtreeQuery(SubTree.of(c, maximum)), subtreeQuery(SubTree.of(c, maximum, 0)));
    }
    assertEquals(1, SubTree.FUNCTION.getMinArgumentNumber());
    assertEquals(3, SubTree.FUNCTION.getMaxArgumentNumber());
    assertTrue(Arrays.asList(SONG.getExpressionFunctions()).contains(SubTree.FUNCTION));
  }

  @Test
  public void test_subtree_ranges_and_loading_depth() {
    assertEquals("(d-de OR d1-de OR d2-de)", subtreeQuery(SubTree.of(c, 1, 1)));
    String descendants = "(d-de OR d1-de OR d2-de OR e-de OR e1-de OR \"e2- de\")";
    assertEquals(descendants, subtreeQuery(SubTree.of(c, 2, 1)));
    assertEquals(descendants, subtreeQuery(SubTree.of(c, -1, 1)));
    assertEquals(descendants, subtreeQuery(SubTree.of(c, -7, 1)));
    assertEquals(descendants, subtreeQuery(SubTree.of(c, Integer.MIN_VALUE, 1)));
    assertEquals("(e-de OR e1-de OR \"e2- de\")", subtreeQuery(SubTree.of(c, 2, 2)));
    for (int maximum : List.of(2, -1, -7)) {
      Expression range = SubTree.of(c, maximum, 1);
      assertEquals(maximum, SubTree.get().getDepth(range.getArguments()));
      assertEquals(
          Map.of("c", maximum),
          ElasticsearchSong.get().concepts(concepts).checkForSubconceptResolution(range));
    }
  }

  @Test
  public void test_subtree_legacy_maximum_coercion_and_fallback() {
    Expression fractional = Exp.function(SubTree.ID, Exp.of(c), Exp.of(new BigDecimal("1.9")));
    assertEquals(subtreeQuery(SubTree.of(c, 1)), subtreeQuery(fractional));
    assertEquals(1, SubTree.get().getDepth(fractional.getArguments()));
    Expression overflow = Exp.function(SubTree.ID, Exp.of(c), Exp.of(new BigDecimal("4294967296")));
    assertEquals(subtreeQuery(SubTree.of(c, 0)), subtreeQuery(overflow));
    Expression malformed = Exp.function(SubTree.ID, Exp.of(c), Exp.of("bad"));
    assertEquals(subtreeQuery(SubTree.of(c)), subtreeQuery(malformed));
    assertThrows(ClassCastException.class, () -> SubTree.get().getDepth(malformed.getArguments()));
    Expression invalidStart = Exp.function(SubTree.ID, Exp.of(c), Exp.of("bad"), Exp.of(-1));
    assertThrows(IllegalArgumentException.class, () -> subtreeQuery(invalidStart));
  }

  @Test
  public void test_subtree_invalid_start_and_range() {
    List<Expression> invalidStarts =
        Arrays.asList(
            null,
            new Expression(),
            Exp.of("1"),
            Exp.of(-1),
            Exp.of(new BigDecimal("0.5")),
            Exp.of(new BigDecimal("2147483648")),
            Exp.of(new NumberValue()),
            new Expression()
                .values(List.of(Expressions.getValue(Exp.of(1)), Expressions.getValue(Exp.of(2)))));
    for (Expression start : invalidStarts) {
      List<Expression> args = new ArrayList<>(Arrays.asList(Exp.of(c), Exp.of(-1), start));
      IllegalArgumentException generation =
          assertThrows(
              IllegalArgumentException.class,
              () -> SubTree.get().generate(args, ElasticsearchSong.get().concepts(concepts)));
      assertTrue(generation.getMessage().contains("startDepth"));
      assertThrows(IllegalArgumentException.class, () -> SubTree.get().getDepth(args));
    }
    Expression reversed = SubTree.of(c, 1, 2);
    assertThrows(IllegalArgumentException.class, () -> subtreeQuery(reversed));
    assertThrows(
        IllegalArgumentException.class,
        () -> ElasticsearchSong.get().concepts(concepts).checkForSubconceptResolution(reversed));
    Expression exactDecimal =
        Exp.function(SubTree.ID, Exp.of(c), Exp.of(1), Exp.of(new BigDecimal("1.000")));
    assertEquals(subtreeQuery(SubTree.of(c, 1, 1)), subtreeQuery(exactDecimal));
  }

  @Test
  public void test_subtree_range_vocabulary_order_dedup_codes_and_languages() {
    Concept child =
        new Cat("child", false)
            .titleDe("shared")
            .titleEn("english")
            .synonymDe("alias")
            .synonymDe("shared")
            .get();
    child.addCodesItem(new Code().name("code name").synonyms(List.of("code alias", "alias")));
    Concept root =
        new Cat("root", false).titleDe("shared").synonymDe("root-only").subCategories(child).get();
    Entities local = Entities.of(root, child);
    ElasticsearchSong song = ElasticsearchSong.get().concepts(local).lang("de");
    assertEquals(
        "(shared OR alias OR \"code name\" OR \"code alias\")",
        Expressions.getStringValue(song.generate(SubTree.of(root, 1, 1))));
    assertEquals(
        List.of("shared", "alias", "code name", "code alias"),
        new ArrayList<>(Entities.getTerms(root, "de", 1, 1)));
    assertEquals(
        List.of("english", "code name", "code alias", "alias"),
        Expressions.getStringValues(
            song.lang("en").getTermsExpression("root", SONG.EXPRESSION_TYPE_TERMS_INITIAL, 1, 1)));
    assertEquals(
        List.of("shared", "english", "alias", "code name", "code alias"),
        Expressions.getStringValues(
            song.lang(null).getTermsExpression(root, SONG.EXPRESSION_TYPE_TERMS_INITIAL, 1, 1)));
    assertEquals(Entities.getTerms(root, "de", null), Entities.getTerms(root, "de", null, 0));
    assertEquals(Entities.getTerms(root, "de", -1), Entities.getTerms(root, "de", -1, 0));
  }

  @Test
  public void test_subtree_empty_range_does_not_restore_root_or_expand_composites() {
    // Empty selections fail closed rather than emitting an invalid query or restoring root terms.
    for (Expression empty :
        List.of(SubTree.of(e, -1, 1), SubTree.of(c, -1, 3), SubTree.of(c, 5, 3))) {
      IllegalArgumentException error =
          assertThrows(IllegalArgumentException.class, () -> subtreeQuery(empty));
      assertTrue(error.getMessage().contains("selected vocabulary is empty"));
      assertTrue(error.getMessage().contains("startDepth="));
      assertTrue(error.getMessage().contains("maxDepth="));
    }
    Concept composite =
        new Cat("composite", true).titleDe("composite-title").expression(SubTree.of(c)).get();
    Concept root = new Cat("root", false).titleDe("root-only").subCategories(composite).get();
    ElasticsearchSong song =
        ElasticsearchSong.get().concepts(Entities.of(root, composite, c)).lang("de");
    assertEquals(
        "(composite-title)", Expressions.getStringValue(song.generate(SubTree.of(root, -1, 1))));
    for (Expression empty : List.of(SubTree.of(root, -1, 2), SubTree.of(composite, -1, 1))) {
      IllegalArgumentException error =
          assertThrows(IllegalArgumentException.class, () -> song.generate(empty));
      assertTrue(error.getMessage().contains("selected vocabulary is empty"));
    }
    Concept noVocabulary = new Cat("empty", false).titleDe("nur-deutsch").get();
    song.concepts(Entities.of(noVocabulary)).lang("en");
    assertTrue(
        assertThrows(IllegalArgumentException.class, () -> song.generate(SubTree.of(noVocabulary)))
            .getMessage()
            .contains("selected vocabulary is empty"));
  }

  @Test
  public void test_distance() {
    log.debug("===== Test Distance =====");
    Expression exp0 = Dist.of(Dist.of(b, 5), 2);
    String query0 =
        ElasticsearchSong.get()
            .getQuery(ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp0));
    assertEquals("(b-de~5 OR b1-de~5 OR b2-de~5)", query0);
    Expression exp1 = Not.of(Dist.of(XProd.of(a, b), 2));
    String query1 =
        ElasticsearchSong.get()
            .getQuery(ElasticsearchSong.get().concepts(concepts).lang("de").generate(exp1));
    assertEquals(
        "NOT (\"a- de b-de\"~2 OR \"a- de b1-de\"~2 OR \"a- de b2-de\"~2 OR \"a1- de b-de\"~2 OR"
            + " \"a1- de b1-de\"~2 OR \"a1- de b2-de\"~2 OR \"a2- de b-de\"~2 OR \"a2- de b1-de\"~2 OR"
            + " \"a2- de b2-de\"~2)",
        query1);
  }

  @Test
  public void test_no_set_language() {
    // if no language is set, it should take all languages
    Expression exp = And.of(de_only, en_and_de);
    String query =
        Expressions.getStringValue(
            ElasticsearchSong.get().concepts(concepts_for_lang).lang(null).generate(exp));
    assertEquals(
        "((de_only OR de_only_syn) AND (de_title OR en_title OR de_syn OR en_syn))", query);
  }

  @Test
  public void test_set_specific_language_accessible() {
    Expression exp = And.of(de_only, en_and_de);
    String query =
        Expressions.getStringValue(
            ElasticsearchSong.get().concepts(concepts_for_lang).lang("de").generate(exp));
    assertEquals("((de_only OR de_only_syn) AND (de_title OR de_syn))", query);
  }

  @Test
  public void test_set_specific_language_not_accessible() {
    Expression exp = And.of(de_only, en_and_de);
    String query =
        Expressions.getStringValue(
            ElasticsearchSong.get().concepts(concepts_for_lang).lang("en").generate(exp));
    assertEquals("((en_title OR en_syn))", query);
  }

  @Test
  public void test_get_subdepth() {
    Expression exp1 = And.of(c, d);
    Map<String, Integer> map1 =
        ElasticsearchSong.get().concepts(concepts).checkForSubconceptResolution(exp1);
    assertEquals(0, map1.size());

    Expression exp2 = And.of(Or.of(a, b), Not.of(SubTree.of(c)));
    Map<String, Integer> map2 =
        ElasticsearchSong.get().concepts(concepts).checkForSubconceptResolution(exp2);
    assertEquals(1, map2.size());

    Expression exp3 = And.of(SubTree.of(a, 1), Not.of(SubTree.of(c)));
    Map<String, Integer> map3 =
        ElasticsearchSong.get().concepts(concepts).checkForSubconceptResolution(exp3);
    assertEquals(2, map3.size());
    assertEquals(1, map3.get("a"));
    assertEquals(-1, map3.get("c"));
  }
}
