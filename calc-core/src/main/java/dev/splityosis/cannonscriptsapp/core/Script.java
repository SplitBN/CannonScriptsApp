package dev.splityosis.cannonscriptsapp.core;

public abstract class Script {

    public abstract void run(ResultList resultsList);

    public ResultList run() {
        ResultList results = new ResultList();
        run(results);
        return results;
    }

    public ResultList runAndPrint() {
        ResultList results = new ResultList();

        results.setOnAdd(result -> {
            System.out.println("Result #"+results.getSize() + ":");
            System.out.println(result.toString(4));
            System.out.println("---------------------");
        });

        run(results);

        if (results.getSize() == 0)
            System.out.println("No results found :(");
        else
            System.out.println("Found "+results.getSize()+" results!");

        return results;
    }

}
