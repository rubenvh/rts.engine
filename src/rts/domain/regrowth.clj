(ns rts.domain.regrowth)

(def growth-rates {:spring 0.01 :summer 0.03 :autumn 0.0 :winter -0.1})

(defn regrown [amount capacity season]
  (let [rate (season growth-rates)]
    (-> rate
        (* capacity)
        (+ amount)
        (min capacity)
        (max 0))))
