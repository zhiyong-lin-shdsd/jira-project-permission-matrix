(function () {
    "use strict";

    function init() {
        var table = document.getElementById("ppm-permission-table");
        var search = document.getElementById("ppm-search");
        var type = document.getElementById("ppm-type-filter");
        var noResults = document.getElementById("ppm-no-results");

        if (!table || !search || !type || !noResults) {
            return;
        }

        var rows = Array.prototype.slice.call(table.querySelectorAll("tbody tr"));

        function applyFilter() {
            var term = search.value.toLocaleLowerCase();
            var selectedType = type.value;
            var visible = 0;

            rows.forEach(function (row) {
                var matchesText = !term || row.getAttribute("data-search").indexOf(term) !== -1;
                var matchesType = selectedType === "all" || row.getAttribute("data-type") === selectedType;
                var show = matchesText && matchesType;
                row.style.display = show ? "" : "none";
                if (show) {
                    visible += 1;
                }
            });

            noResults.hidden = visible !== 0;
        }

        search.addEventListener("input", applyFilter);
        type.addEventListener("change", applyFilter);
    }

    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", init);
    } else {
        init();
    }
}());
