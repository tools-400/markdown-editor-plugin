/*
 * Script of the preview page. It runs in the Internet Explorer 11, too: no
 * newer JavaScript than ES5.
 *
 * The blocks of the document have the number of their first line in the source
 * as attribute "data-line". Lines are numbers with a fraction, starting at 0;
 * -1 is the end of the document.
 */
var markdownPreview = (function () {

    var END = -1;

    var scrollLine = 0;
    var scrollLineCount = 0;
    var scrollPosition = -1;

    function getLine(element) {
        return parseInt(element.getAttribute('data-line'), 10);
    }

    function getTop(element) {
        return element.getBoundingClientRect().top + window.pageYOffset;
    }

    /** The end of the page, up to which the browser can scroll. */
    function getMaxPosition() {
        return document.documentElement.scrollHeight - document.documentElement.clientHeight;
    }

    /**
     * Finds the last block, for which the condition is true, and returns the
     * lines and positions between it and the next block.
     */
    function findSection(lineCount, condition) {
        var blocks = document.querySelectorAll('[data-line]');
        var low = 0;
        var high = blocks.length;
        while (low < high) {
            var middle = (low + high) >> 1;
            if (condition(blocks[middle])) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        var block = low > 0 ? blocks[low - 1] : null;
        var next = low < blocks.length ? blocks[low] : null;
        return {
            line: block ? getLine(block) : 0,
            top: block ? getTop(block) : 0,
            endLine: next ? getLine(next) : lineCount,
            bottom: next ? getTop(next) : document.documentElement.scrollHeight
        };
    }

    function interpolate(value, start, end, targetStart, targetEnd) {
        var part = end > start ? Math.min(1, Math.max(0, (value - start) / (end - start))) : 0;
        return targetStart + part * (targetEnd - targetStart);
    }

    function scrollTo(line, lineCount) {
        var position = 0;
        if (line === END) {
            position = getMaxPosition();
        } else if (line > 0) {
            var section = findSection(lineCount, function (block) {
                return getLine(block) <= line;
            });
            position = interpolate(line, section.line, section.endLine, section.top, section.bottom);
        }
        window.scrollTo(0, Math.round(position));
        scrollLine = line;
        scrollLineCount = lineCount;
        scrollPosition = window.pageYOffset;
    }

    function getTopLine(lineCount) {
        var position = window.pageYOffset;
        if (position <= 0) {
            return 0;
        }
        if (position >= getMaxPosition() - 1) {
            return END;
        }
        var section = findSection(lineCount, function (block) {
            return getTop(block) <= position;
        });
        return interpolate(position, section.top, section.bottom, section.line, section.endLine);
    }

    function setBody(html) {
        document.body.innerHTML = html;
    }

    // The menu of Edge offers to print the page or to inspect it, which does
    // not belong to the preview. The Internet Explorer gets no menu either.
    document.addEventListener('contextmenu', function (event) {
        event.preventDefault();
    });

    // An image without a size moves the text below it as soon as it is loaded
    document.addEventListener('load', function (event) {
        if (event.target.tagName === 'IMG' && scrollLine !== 0 && Math.abs(window.pageYOffset - scrollPosition) < 2) {
            scrollTo(scrollLine, scrollLineCount);
        }
    }, true);

    return {
        scrollTo: scrollTo,
        getTopLine: getTopLine,
        setBody: setBody
    };
}());
