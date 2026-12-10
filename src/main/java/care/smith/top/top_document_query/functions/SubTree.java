package care.smith.top.top_document_query.functions;

import care.smith.top.model.Entity;
import care.smith.top.model.Expression;
import care.smith.top.model.ExpressionFunction;
import care.smith.top.model.ExpressionFunction.NotationEnum;
import care.smith.top.top_document_query.SONG;
import care.smith.top.top_document_query.util.Expressions;
import care.smith.top.top_document_query.util.builder.Exp;
import java.util.List;
import java.util.stream.Collectors;

public class SubTree extends TextFunction implements SubEntitiesNeeded {

  public static final String ID = "SubTree";
  private static final NotationEnum NOTATION = NotationEnum.PREFIX;

  public static final ExpressionFunction FUNCTION =
      new ExpressionFunction()
          .id(ID)
          .title(ID)
          .notation(NOTATION)
          .minArgumentNumber(1)
          .maxArgumentNumber(3);

  private static SubTree INSTANCE = new SubTree();

  private SubTree() {
    super(ID, ID, NOTATION);
  }

  public static SubTree get() {
    return INSTANCE;
  }

  public static Expression of(Expression arg) {
    return Exp.function(ID, arg);
  }

  public static Expression of(Entity arg) {
    return of(Exp.of(arg));
  }

  public static Expression of(String conceptId) {
    return of(Exp.ofEntity(conceptId));
  }

  public static Expression of(Expression arg, int level) {
    return Exp.function(ID, arg, Exp.of(level));
  }

  public static Expression of(Entity arg, int level) {
    return of(Exp.of(arg), level);
  }

  public static Expression of(String conceptId, int level) {
    return of(Exp.ofEntity(conceptId), level);
  }

  public static Expression of(Expression arg, int maxDepth, int startDepth) {
    return Exp.function(ID, arg, Exp.of(maxDepth), Exp.of(startDepth));
  }

  public static Expression of(Entity arg, int maxDepth, int startDepth) {
    return of(Exp.of(arg), maxDepth, startDepth);
  }

  public static Expression of(String conceptId, int maxDepth, int startDepth) {
    return of(Exp.ofEntity(conceptId), maxDepth, startDepth);
  }

  @Override
  public Expression generate(List<Expression> args, SONG song) {
    if (args == null || args.isEmpty()) return new Expression();
    Expression arg = args.get(0);
    int subTreeLevel = -1;
    try {
      subTreeLevel = getMaximumDepth(args);
    } catch (Exception e) {
      LOGGER.warning(
          String.format(
              "Encountered error when getting NumberValue for '%s'. Using -1 as distance",
              args.get(1)));
    }
    int startDepth = getStartDepth(args, subTreeLevel);
    if (arg.getEntityId() == null) return new Expression();
    Expression terms =
        song.getTermsExpression(
            arg.getEntityId(), SONG.EXPRESSION_TYPE_TERMS_INITIAL, subTreeLevel, startDepth);
    if (!Expressions.hasValues(terms))
      throw new IllegalArgumentException(
          "SubTree selected vocabulary is empty for root '"
              + arg.getEntityId()
              + "' with startDepth="
              + startDepth
              + " and maxDepth="
              + subTreeLevel);
    String query =
        Expressions.getStringValues(terms).stream()
            .map(s -> s.split("\\s+").length > 1 ? String.format("\"%s\"", s) : s)
            .collect(Collectors.joining(" OR "));
    return Exp.of("(" + query + ")").type(SONG.EXPRESSION_TYPE_QUERY);
  }

  @Override
  public int getDepth(List<Expression> args) {
    int maxDepth = getMaximumDepth(args);
    getStartDepth(args, maxDepth);
    return maxDepth;
  }

  private int getMaximumDepth(List<Expression> args) {
    if (args == null || args.size() < 2) return -1;
    return Expressions.getNumberValue(args.get(1)).intValue();
  }

  private int getStartDepth(List<Expression> args, int maxDepth) {
    if (args == null || args.size() < 3) return 0;
    int startDepth;
    try {
      Expression start = args.get(2);
      if (start == null || !Expressions.hasSingleValue(start))
        throw new IllegalArgumentException("Expected one numeric value");
      startDepth = Expressions.getNumberValue(start).intValueExact();
    } catch (RuntimeException e) {
      throw new IllegalArgumentException(
          "SubTree startDepth must be an exact nonnegative integer within the Java int range", e);
    }
    if (startDepth < 0)
      throw new IllegalArgumentException("SubTree startDepth must be nonnegative");
    if (maxDepth >= 0 && startDepth > maxDepth)
      throw new IllegalArgumentException("SubTree startDepth must not exceed maxDepth");
    return startDepth;
  }
}
