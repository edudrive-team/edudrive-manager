/// Page de résultats d'une liste paginée de l'API (`items`, `total`, `page`, `size`).
class Paged<T> {
  const Paged({required this.items, required this.total, required this.page, required this.size});

  final List<T> items;
  final int total;
  final int page;
  final int size;

  bool get hasNext => (page + 1) * size < total;
}
